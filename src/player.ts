import type { EventSubscription } from 'expo-modules-core';
import { Platform } from 'react-native';
import PlayerModule from './modules/PlayerModule';
import NativeInstance from './nativeInstance';
import type { SourceConfig } from './source';
import { Source } from './source';
import type { AudioTrack } from './audioTrack';
import type { SubtitleTrack } from './subtitleTrack';
import type { OfflineContentManager, OfflineSourceOptions } from './offline';
import type { Thumbnail } from './thumbnail';
import { AnalyticsApi } from './analytics/player';
import type { PlayerConfig } from './playerConfig';
import type { AdBreak, AdItem, ImaSettings } from './advertising';
import { BufferApi } from './bufferApi';
import { MediaControlsApi } from './mediaControlsApi';
import type { VideoQuality } from './media';
import { Network } from './network';
import { DecoderConfigBridge } from './decoder';
import type { PlaylistConfig } from './playlist';
import { PlaylistApi } from './playlist';
import { validatePlaylistConfig } from './playlist/validatePlaylistConfig';
import type { PlayerEventMap } from './eventMap';
import { EventListeners } from './utils/eventListeners';
import { getSourceOwner, setSourceOwner } from './utils/sourceOwners';

/**
 * Loads, controls and renders audio and video content represented through {@link Source}s. A player
 * instance can be created via the {@link usePlayer} hook and will idle until one or more {@link Source}s are
 * loaded. Once {@link Player.load} or {@link Player.loadSource} is called, the player becomes active and initiates necessary downloads to
 * start playback of the loaded source(s).
 *
 * Commands return a Promise that settles when the native call finishes. Playback readiness and
 * state changes are reported through events.
 *
 * Can be attached to {@link PlayerView} component in order to use Bitmovin's Player Web UI.
 * @see PlayerView
 */
export class Player extends NativeInstance<PlayerConfig> {
  /**
   * Whether the native `Player` object has been created.
   */
  isInitialized = false;
  /**
   * Whether the native `Player` object has been disposed.
   */
  isDestroyed = false;
  /**
   * The `AnalyticsApi` for interactions regarding the `Player`'s analytics.
   *
   * `undefined` if the player was created without analytics support.
   */
  analytics?: AnalyticsApi = undefined;
  /**
   * The {@link BufferApi} for interactions regarding the buffer.
   */
  buffer: BufferApi = new BufferApi(this.nativeId);
  /**
   * The {@link MediaControlsApi} for interactions regarding the Player's media controls integration.
   *
   * @platform iOS, tvOS
   */
  mediaControls: MediaControlsApi = new MediaControlsApi(this.nativeId);
  /**
   * All {@link Source}s handed to the native player, keyed by {@link Source.nativeId}.
   * Used to resolve native sources back to their JS instances.
   */
  private readonly knownSources = new Map<string, Source>();
  /**
   * The {@link PlaylistApi} for interactions regarding the playlist of the playback session.
   *
   * @experimental
   */
  playlist: PlaylistApi = new PlaylistApi(
    this.nativeId,
    this.knownSources,
    (sources) => this.takeOwnership(sources)
  );

  private network?: Network;

  private decoderConfig?: DecoderConfigBridge;
  private onShouldLoadAdItemSubscription?: EventSubscription;
  private onShouldPlayAdBreakSubscription?: EventSubscription;
  private onImaBeforeInitializationSubscription?: EventSubscription;
  private initialization?: Promise<void>;
  private readonly eventListeners = new EventListeners<PlayerEventMap>(
    this.nativeId,
    PlayerModule,
    (listener) => PlayerModule.addListener('onPlayerEvent', listener)
  );
  /**
   * Allocates the native `Player` instance and its resources natively.
   * Calls made while an initialization is in progress share it.
   */
  initialize = (): Promise<void> => {
    this.initialization ??= this.initializeNative().finally(() => {
      this.initialization = undefined;
    });
    return this.initialization;
  };

  private initializeNative = async (): Promise<void> => {
    if (!this.isInitialized) {
      this.ensureShouldLoadAdItemListener();
      this.ensureShouldPlayAdBreakListener();
      this.ensureImaBeforeInitializationListener();
      if (this.config?.networkConfig) {
        this.network = new Network(this.config.networkConfig);
        await this.network.initialize();
      }
      await this.maybeInitDecoderConfig();
      const analyticsConfig = this.config?.analyticsConfig;
      if (analyticsConfig) {
        await PlayerModule.initializeWithAnalyticsConfig(
          this.nativeId,
          analyticsConfig,
          this.config,
          this.network?.nativeId,
          this.decoderConfig?.nativeId
        );
        this.analytics = new AnalyticsApi(this.nativeId);
      } else {
        await PlayerModule.initializeWithConfig(
          this.nativeId,
          this.config,
          this.network?.nativeId,
          this.decoderConfig?.nativeId
        );
      }

      this.isInitialized = true;
      this.eventListeners.attachNative();
    }
    return Promise.resolve();
  };

  /**
   * Destroys the native `Player` and releases all of its allocated resources.
   *
   * Also destroys every {@link Source} this player was the last to load or add to its playlist, including ones
   * it no longer plays, e.g. after {@link Player.unload} or a later load. A source loaded into another player
   * since, or removed via {@link PlaylistApi.remove} or {@link PlaylistApi.removeAt}, is not destroyed.
   *
   * Known limitations:
   * - Sources that left the player through {@link Player.unload} or a later load stay allocated until the player
   *   is destroyed.
   * - {@link Source.on} listeners do not receive the final `sourceUnloaded` when the player is destroyed.
   */
  destroy = (): Promise<void> => {
    if (!this.isDestroyed) {
      // Remove the listeners only after the native destroy, so they still receive the `destroy` event.
      const destruction = PlayerModule.destroy(this.nativeId).finally(() => {
        this.eventListeners.removeAll();
      });
      this.knownSources.forEach((source) => {
        if (getSourceOwner(source) === this.nativeId) {
          source.destroy();
        }
      });
      this.knownSources.clear();
      void this.network?.destroy();
      void this.decoderConfig?.destroy();
      this.onShouldLoadAdItemSubscription?.remove();
      this.onShouldPlayAdBreakSubscription?.remove();
      this.onImaBeforeInitializationSubscription?.remove();
      this.onShouldLoadAdItemSubscription = undefined;
      this.onShouldPlayAdBreakSubscription = undefined;
      this.onImaBeforeInitializationSubscription = undefined;
      this.isDestroyed = true;
      return destruction;
    }
    return Promise.resolve();
  };

  private ensureShouldLoadAdItemListener = () => {
    const callback = this.config?.advertisingConfig?.shouldLoadAdItem;
    if (!callback) {
      return;
    }
    if (this.onShouldLoadAdItemSubscription) {
      return;
    }
    this.onShouldLoadAdItemSubscription = PlayerModule.addListener(
      'onShouldLoadAdItem',
      ({ nativeId, id, adItem }) => {
        if (nativeId !== this.nativeId) {
          return;
        }
        const cloned: AdItem = {
          ...adItem,
          sources: adItem.sources.map((source) => ({ ...source })),
        };
        let shouldLoad = true;
        try {
          const shouldLoadResult = callback(cloned);
          shouldLoad =
            typeof shouldLoadResult === 'boolean' ? shouldLoadResult : true;
        } catch {
          shouldLoad = true;
        }
        void PlayerModule.setShouldLoadAdItem(id, shouldLoad);
      }
    );
  };

  /**
   * Loads a new {@link Source} from `sourceConfig` into the player.
   */
  load = (sourceConfig: SourceConfig): Promise<void> => {
    return this.loadSource(new Source(sourceConfig));
  };

  /**
   * Loads the downloaded content from {@link OfflineContentManager} into the player.
   */
  loadOfflineContent = (
    offlineContentManager: OfflineContentManager,
    options?: OfflineSourceOptions
  ): Promise<void> => {
    return PlayerModule.loadOfflineContent(
      this.nativeId,
      offlineContentManager.nativeId,
      options
    );
  };

  /**
   * Loads the given {@link Source} into the player.
   * The player destroys the source when it is destroyed, see {@link Player.destroy}.
   *
   * Logs a warning if the load fails before it starts, e.g. because the source cannot be initialized or is
   * attached to another player.
   */
  loadSource = (source: Source): Promise<void> => {
    this.knownSources.set(source.nativeId, source);
    const loading = source
      .initialize()
      .then(() => PlayerModule.loadSource(this.nativeId, source.nativeId))
      .then(() => this.takeOwnership([source]));
    void loading.catch(this.warnLoadFailed);
    return loading;
  };

  /**
   * Reports failed loads even when the caller ignores the returned promise.
   */
  private warnLoadFailed = (error: unknown) => {
    const reason = error instanceof Error ? error.message : String(error);
    console.warn(
      `[Player ${this.nativeId}] The load failed and has no effect: ${reason}`
    );
  };

  /**
   * Makes this player the owner of `sources` after native attached them to it, so that it destroys them with
   * itself. Called in the order native ran the loads, adds and removes, so the last one wins.
   */
  private takeOwnership = (sources: Source[]) => {
    if (!this.isDestroyed) {
      sources.forEach((source) => {
        // A `remove` of the source that native ran before can resolve after the load or add registered it.
        this.knownSources.set(source.nativeId, source);
        setSourceOwner(source, this.nativeId);
      });
      return;
    }
    // The player was destroyed while the load was pending, so native did not attach the sources. Destroy the
    // ones no other player owns, as nobody else would.
    sources
      .filter((source) => getSourceOwner(source) === undefined)
      .forEach((source) => source.destroy());
  };

  /**
   * Gets the currently active {@link Source} of the playback session.
   *
   * @returns the active source, or `undefined` if there is no active playback session or the active source was
   * not created through a {@link Source} instance (e.g. offline content).
   */
  getSource = async (): Promise<Source | undefined> => {
    const sourceNativeId = await PlayerModule.source(this.nativeId);
    return sourceNativeId ? this.knownSources.get(sourceNativeId) : undefined;
  };

  /**
   * Starts a new playback session consisting of {@link PlaylistConfig.sources}.
   * The first source becomes active immediately. An already active playback session is unloaded first.
   *
   * Only one source is active at a time and all player APIs (e.g. time, duration, seeking) act on the active
   * source; there is no playlist-wide time. Source events of inactive sources, such as `SourceLoaded` of a
   * preloaded source, are not emitted by the player; use {@link Source.on} to receive them. Only `sourceError`
   * is also emitted for inactive sources, without identifying the source. Ads scheduled
   * via the advertising config only apply to the first source.
   *
   * On iOS and tvOS, only HLS, progressive and `movpkg` sources can be part of a playlist.
   *
   * The player destroys the sources when it is destroyed, unless they were loaded into another player since or
   * removed via {@link PlaylistApi.remove} or {@link PlaylistApi.removeAt}; see {@link Player.destroy}.
   *
   * Throws if `sources` is empty or contains a source more than once, `options.replayMode` is unknown, a source
   * was destroyed, or (on iOS and tvOS) a source has an unsupported type. Logs a warning if the load fails before
   * it starts for a reason only known natively, e.g. because a source cannot be initialized or is attached to
   * another player.
   *
   * Known limitations:
   * - Sources that left the player through {@link Player.unload} or a later load stay allocated until the player
   *   is destroyed.
   * - Sources removed via {@link PlaylistApi.remove} or {@link PlaylistApi.removeAt} are not destroyed with the
   *   player and must be destroyed via {@link Source.destroy} once they are no longer needed.
   *
   * See {@link Player.destroy} for all known limitations of the source lifecycle.
   *
   * @experimental
   */
  loadPlaylist = (playlistConfig: PlaylistConfig): Promise<void> => {
    validatePlaylistConfig(playlistConfig);
    playlistConfig.sources.forEach((source) =>
      this.knownSources.set(source.nativeId, source)
    );
    const loading = Promise.all(
      playlistConfig.sources.map((source) => source.initialize())
    )
      .then(() =>
        PlayerModule.loadPlaylist(
          this.nativeId,
          playlistConfig.sources.map((source) => source.nativeId),
          playlistConfig.options
        )
      )
      .then(() => this.takeOwnership(playlistConfig.sources));
    void loading.catch(this.warnLoadFailed);
    return loading;
  };

  /**
   * Registers `listener` to be called whenever the player emits `eventName`, independent of any
   * {@link PlayerView}. The player emits its own events and the source events of the active source only,
   * except `sourceError`, which it also emits for inactive sources without identifying the source;
   * use {@link Source.on} for events of a specific source, including while it is inactive.
   *
   * Listeners registered before the player is initialized are attached during {@link Player.initialize},
   * and listeners registered before loading receive the events of that load, such as `playerActive`.
   * All listeners are removed when the player is destroyed. Calling it on a destroyed player has no effect
   * and logs a warning.
   * Registering the same `listener` again for `eventName` has no effect; use {@link Player.off} to remove it.
   *
   * @param eventName - The name of the event, e.g. `playerActive`.
   * @param listener - The function called with the event.
   */
  on = <K extends keyof PlayerEventMap>(
    eventName: K,
    listener: (event: PlayerEventMap[K]) => void
  ): void => {
    if (this.isDestroyed) {
      console.warn(
        `[Player ${this.nativeId}] The player was destroyed and must not be used any more, therefore on has no effect.`
      );
      return;
    }
    this.eventListeners.on(eventName, listener);
  };

  /**
   * Removes a `listener` previously registered for `eventName` via {@link Player.on}.
   * Has no effect if the listener is not registered.
   *
   * @param eventName - The name of the event.
   * @param listener - The function passed to {@link Player.on}.
   */
  off = <K extends keyof PlayerEventMap>(
    eventName: K,
    listener: (event: PlayerEventMap[K]) => void
  ): void => {
    this.eventListeners.off(eventName, listener);
  };

  /**
   * Unloads all {@link Source}s from the player.
   */
  unload = (): Promise<void> => {
    return PlayerModule.unload(this.nativeId);
  };

  /**
   * Starts or resumes playback after being paused. Has no effect if the player is already playing.
   */
  play = (): Promise<void> => {
    return PlayerModule.play(this.nativeId);
  };

  /**
   * Pauses the video if it is playing. Has no effect if the player is already paused.
   */
  pause = (): Promise<void> => {
    return PlayerModule.pause(this.nativeId);
  };

  /**
   * Seeks to the given playback time specified by the parameter `time` in seconds. Must not be
   * greater than the total duration of the video. Has no effect when watching a live stream since
   * seeking is not possible.
   *
   * @param time - The time to seek to in seconds.
   */
  seek = (time: number): Promise<void> => {
    return PlayerModule.seek(this.nativeId, time);
  };

  /**
   * Shifts the time to the given `offset` in seconds from the live edge. The resulting offset has to be within the
   * timeShift window as specified by `maxTimeShift` (which is a negative value) and 0. When the provided `offset` is
   * positive, it will be interpreted as a UNIX timestamp in seconds and converted to fit into the timeShift window.
   * When the provided `offset` is negative, but lower than `maxTimeShift`, then it will be clamped to `maxTimeShift`.
   * Has no effect for VoD.
   *
   * Has no effect if no sources are loaded.
   *
   * @param offset - Target offset from the live edge in seconds.
   */
  timeShift = (offset: number): Promise<void> => {
    return PlayerModule.timeShift(this.nativeId, offset);
  };

  /**
   * Mutes the player if an audio track is available. Has no effect if the player is already muted.
   */
  mute = (): Promise<void> => {
    return PlayerModule.mute(this.nativeId);
  };

  /**
   * Unmutes the player if it is muted. Has no effect if the player is already unmuted.
   */
  unmute = (): Promise<void> => {
    return PlayerModule.unmute(this.nativeId);
  };

  /**
   * Sets the player's volume between 0 (silent) and 100 (max volume).
   *
   * @param volume - The volume level to set.
   */
  setVolume = (volume: number): Promise<void> => {
    return PlayerModule.setVolume(this.nativeId, volume);
  };

  private ensureShouldPlayAdBreakListener = () => {
    if (Platform.OS !== 'android') {
      return;
    }
    const callback = this.config?.advertisingConfig?.shouldPlayAdBreak;
    if (!callback) {
      return;
    }
    if (this.onShouldPlayAdBreakSubscription) {
      return;
    }
    this.onShouldPlayAdBreakSubscription = PlayerModule.addListener(
      'onShouldPlayAdBreak',
      ({ nativeId, id, adBreak }) => {
        if (nativeId !== this.nativeId) {
          return;
        }
        const cloned: AdBreak = {
          ...adBreak,
          ads: adBreak.ads.map((ad) => ({
            ...ad,
            data: ad.data ? { ...ad.data } : undefined,
          })),
        };
        let shouldPlay = true;
        try {
          const shouldPlayResult = callback(cloned);
          shouldPlay =
            typeof shouldPlayResult === 'boolean' ? shouldPlayResult : true;
        } catch {
          shouldPlay = true;
        }
        void PlayerModule.setShouldPlayAdBreak(id, shouldPlay);
      }
    );
  };

  private ensureImaBeforeInitializationListener = () => {
    const callback = this.config?.advertisingConfig?.ima?.beforeInitialization;
    if (!callback) {
      return;
    }
    if (!PlayerModule.isGoogleImaEnabled) {
      console.warn(
        'advertisingConfig.ima.beforeInitialization is ignored because Google IMA is disabled. ' +
          'Set features.googleIMA to true in the Bitmovin config plugin and rebuild the native app. ' +
          'See the "Google IMA" section of the bitmovin-player-react-native README.'
      );
      return;
    }
    if (this.onImaBeforeInitializationSubscription) {
      return;
    }
    this.onImaBeforeInitializationSubscription = PlayerModule.addListener(
      'onImaBeforeInitialization',
      ({ nativeId, id, settings }) => {
        if (nativeId !== this.nativeId) {
          return;
        }
        const cloned: ImaSettings = { ...settings };
        let prepared = cloned;
        try {
          const result = callback(cloned);
          prepared =
            result && typeof result === 'object'
              ? { ...cloned, ...result }
              : cloned;
        } catch {
          prepared = cloned;
        }
        void PlayerModule.setPreparedImaSettings(id, prepared);
      }
    );
  };

  /**
   * @returns The player's current volume level.
   */
  getVolume = async (): Promise<number> => {
    return (await PlayerModule.getVolume(this.nativeId)) ?? 0;
  };

  /**
   * @returns The current playback time in seconds.
   *
   * For VoD streams the returned time ranges between 0 and the duration of the asset.
   *
   * For live streams it can be specified if an absolute UNIX timestamp or a value
   * relative to the playback start should be returned.
   *
   * @param mode - The time mode to specify: an absolute UNIX timestamp ('absolute') or relative time ('relative').
   */
  getCurrentTime = async (
    mode: 'relative' | 'absolute' = 'absolute'
  ): Promise<number> => {
    return (await PlayerModule.currentTime(this.nativeId, mode)) ?? 0;
  };

  /**
   * @returns The total duration in seconds of the current video or INFINITY if it’s a live stream.
   */
  getDuration = async (): Promise<number> => {
    return (await PlayerModule.duration(this.nativeId)) ?? 0;
  };

  /**
   * @returns `true` if the player is muted.
   */
  isMuted = async (): Promise<boolean> => {
    return (await PlayerModule.isMuted(this.nativeId)) ?? false;
  };

  /**
   * @returns `true` if the player is currently playing, i.e. has started and is not paused.
   */
  isPlaying = async (): Promise<boolean> => {
    return (await PlayerModule.isPlaying(this.nativeId)) ?? false;
  };

  /**
   * @returns `true` if the player has started playback but it's currently paused.
   */
  isPaused = async (): Promise<boolean> => {
    return (await PlayerModule.isPaused(this.nativeId)) ?? false;
  };

  /**
   * @returns `true` if the displayed video is a live stream.
   */
  isLive = async (): Promise<boolean> => {
    return (await PlayerModule.isLive(this.nativeId)) ?? false;
  };

  /**
   * @platform iOS
   * @returns `true` when media is played externally using AirPlay.
   */
  isAirPlayActive = async (): Promise<boolean> => {
    if (Platform.OS === 'android') {
      console.warn(
        `[Player ${this.nativeId}] Method isAirPlayActive is not available for Android. Only iOS devices.`
      );
      return false;
    }
    return (await PlayerModule.isAirPlayActive(this.nativeId)) ?? false;
  };

  /**
   * @platform iOS
   * @returns `true` when AirPlay is available.
   */
  isAirPlayAvailable = async (): Promise<boolean> => {
    if (Platform.OS === 'android') {
      console.warn(
        `[Player ${this.nativeId}] Method isAirPlayAvailable is not available for Android. Only iOS devices.`
      );
      return false;
    }
    return (await PlayerModule.isAirPlayAvailable(this.nativeId)) ?? false;
  };

  /**
   * Displays the system AirPlay route selection menu, allowing the user to pick
   * an AirPlay target for the current playback.
   *
   * @platform iOS
   */
  showAirPlayTargetPicker = (): Promise<void> => {
    if (Platform.OS !== 'ios' || Platform.isTV) {
      console.warn(
        `[Player ${this.nativeId}] Method showAirPlayTargetPicker is only available on iOS (not Android/tvOS).`
      );
      return Promise.resolve();
    }
    return PlayerModule.showAirPlayTargetPicker(this.nativeId);
  };

  /**
   * @returns The currently selected audio track or `null`.
   */
  getAudioTrack = async (): Promise<AudioTrack | null> => {
    return PlayerModule.getAudioTrack(this.nativeId);
  };

  /**
   * @returns An array containing {@link AudioTrack} objects for all available audio tracks.
   */
  getAvailableAudioTracks = async (): Promise<AudioTrack[]> => {
    return PlayerModule.getAvailableAudioTracks(this.nativeId);
  };

  /**
   * Sets the audio track to the ID specified by trackIdentifier. A list can be retrieved by calling getAvailableAudioTracks.
   *
   * @param trackIdentifier - The {@link AudioTrack.identifier} to be set.
   */
  setAudioTrack = async (trackIdentifier: string): Promise<void> => {
    return PlayerModule.setAudioTrack(this.nativeId, trackIdentifier);
  };

  /**
   * @returns The currently selected {@link SubtitleTrack} or `null`.
   */
  getSubtitleTrack = async (): Promise<SubtitleTrack | null> => {
    return PlayerModule.getSubtitleTrack(this.nativeId);
  };

  /**
   * @returns An array containing SubtitleTrack objects for all available subtitle tracks.
   */
  getAvailableSubtitles = async (): Promise<SubtitleTrack[]> => {
    return PlayerModule.getAvailableSubtitles(this.nativeId);
  };

  /**
   * Sets the subtitle track to the ID specified by trackIdentifier. A list can be retrieved by calling getAvailableSubtitles.
   * Pass `undefined` to disable subtitles.
   *
   * @param trackIdentifier - The {@link SubtitleTrack.identifier} to be set.
   */
  setSubtitleTrack = async (
    trackIdentifier: string | undefined
  ): Promise<void> => {
    return PlayerModule.setSubtitleTrack(
      this.nativeId,
      trackIdentifier ?? null
    );
  };

  /**
   * Dynamically schedules the {@link AdItem} for playback.
   * Has no effect if there is no active playback session.
   *
   * @param adItem - Ad to be scheduled for playback.
   *
   * @platform iOS, Android
   */
  scheduleAd = (adItem: AdItem): Promise<void> => {
    return PlayerModule.scheduleAd(this.nativeId, adItem);
  };

  /**
   * Skips the current ad.
   * Has no effect if the current ad is not skippable or if no ad is being played back.
   *
   * Also dismisses a visible pause ad. The main content stays paused.
   *
   * @platform iOS, Android
   */
  skipAd = (): Promise<void> => {
    return PlayerModule.skipAd(this.nativeId);
  };

  /**
   * @returns `true` while an ad is being played back or when main content playback has been paused for ad playback.
   * `false` while a pause ad is shown.
   *
   * @platform iOS, Android
   */
  isAd = async (): Promise<boolean> => {
    return (await PlayerModule.isAd(this.nativeId)) ?? false;
  };

  /**
   * The current time shift of the live stream in seconds. This value is always 0 if the active {@link Source} is not a
   * live stream or no sources are loaded.
   */
  getTimeShift = async (): Promise<number> => {
    return (await PlayerModule.getTimeShift(this.nativeId)) ?? 0;
  };

  /**
   * The limit in seconds for time shifting. This value is either negative or 0 and it is always 0 if the active
   * {@link Source} is not a live stream or no sources are loaded.
   */
  getMaxTimeShift = async (): Promise<number> => {
    return (await PlayerModule.getMaxTimeShift(this.nativeId)) ?? 0;
  };

  /**
   * Sets the upper bitrate boundary for video qualities. All qualities with a bitrate
   * that is higher than this threshold will not be eligible for automatic quality selection.
   *
   * Can be set to `null` for no limitation.
   */
  setMaxSelectableBitrate = (bitrate: number | null): Promise<void> => {
    return PlayerModule.setMaxSelectableBitrate(this.nativeId, bitrate || -1);
  };

  /**
   * @returns a {@link Thumbnail} for the specified playback time for the currently active source if available.
   * Supported thumbnail formats are:
   * - `WebVtt` configured via {@link SourceConfig.thumbnailTrack}, on all supported platforms
   * - HLS `Image Media Playlist` in the multivariant playlist, Android-only
   * - DASH `Image Adaptation Set` as specified in DASH-IF IOP, Android-only
   * If a `WebVtt` thumbnail track is provided, any potential in-manifest thumbnails are ignored on Android.
   *
   * @param time - The time in seconds for which to retrieve the thumbnail.
   */
  getThumbnail = async (time: number): Promise<Thumbnail | null> => {
    return PlayerModule.getThumbnail(this.nativeId, time);
  };

  /**
   * Whether casting to a cast-compatible remote device is available. {@link CastAvailableEvent} signals when
   * casting becomes available.
   *
   * @platform iOS, Android
   */
  isCastAvailable = async (): Promise<boolean> => {
    return (await PlayerModule.isCastAvailable(this.nativeId)) ?? false;
  };

  /**
   * Whether video is currently being casted to a remote device and not played locally.
   *
   * @platform iOS, Android
   */
  isCasting = async (): Promise<boolean> => {
    return (await PlayerModule.isCasting(this.nativeId)) ?? false;
  };

  /**
   * Initiates casting the current video to a cast-compatible remote device. The user has to choose to which device it
   * should be sent.
   *
   * @platform iOS, Android
   */
  castVideo = (): Promise<void> => {
    return PlayerModule.castVideo(this.nativeId);
  };

  /**
   * Stops casting the current video. Has no effect if {@link Player.isCasting} is `false`.
   *
   * @platform iOS, Android
   */
  castStop = (): Promise<void> => {
    return PlayerModule.castStop(this.nativeId);
  };

  /**
   * Returns the currently selected video quality.
   * @returns The currently selected video quality.
   */
  getVideoQuality = async (): Promise<VideoQuality> => {
    return PlayerModule.getVideoQuality(this.nativeId);
  };

  /**
   * Returns an array containing all available video qualities the player can adapt between.
   * @returns An array containing all available video qualities the player can adapt between.
   */
  getAvailableVideoQualities = async (): Promise<VideoQuality[]> => {
    return PlayerModule.getAvailableVideoQualities(this.nativeId);
  };

  /**
   * Sets the video quality.
   * @platform Android
   *
   * @param qualityId value obtained from {@link VideoQuality}'s `id` property, which can be obtained via `Player.getAvailableVideoQualities()` to select a specific quality. To use automatic quality selection, 'auto' can be passed here.
   */
  setVideoQuality = (qualityId: string): Promise<void> => {
    if (Platform.OS !== 'android') {
      console.warn(
        `[Player ${this.nativeId}] Method setVideoQuality is not available for iOS and tvOS devices. Only Android devices.`
      );
      return Promise.resolve();
    }
    return PlayerModule.setVideoQuality(this.nativeId, qualityId);
  };

  /**
   * Sets the playback speed of the player. Fast forward, slow motion and reverse playback are supported.
   * @remarks
   * Platform: iOS, tvOS
   *
   * - Slow motion is indicated by values between `0` and `1`.
   * - Fast forward by values greater than `1`.
   * - Slow reverse is used by values between `0` and `-1`, and fast reverse is used by values less than `-1`. iOS and tvOS only.
   * - Negative values are ignored during Casting and on Android.
   * - During reverse playback the playback will continue until the beginning of the active source is
   *   reached. When reaching the beginning of the source, playback will be paused and the playback
   *   speed will be reset to its default value of `1`. No {@link PlaybackFinishedEvent} will be
   *   emitted in this case.
   *
   * @param playbackSpeed - The playback speed to set.
   */
  setPlaybackSpeed = (playbackSpeed: number): Promise<void> => {
    return PlayerModule.setPlaybackSpeed(this.nativeId, playbackSpeed);
  };

  /**
   * @see {@link setPlaybackSpeed} for details on which values playback speed can assume.
   * @returns The player's current playback speed.
   */
  getPlaybackSpeed = async (): Promise<number> => {
    return (await PlayerModule.getPlaybackSpeed(this.nativeId)) ?? 0;
  };

  /**
   * Checks the possibility to play the media at specified playback speed.
   * @param playbackSpeed - The playback speed to check.
   * @returns `true` if it's possible to play the media at the specified playback speed, otherwise `false`. On Android it always returns `undefined`.
   * @platform iOS, tvOS
   */
  canPlayAtPlaybackSpeed = async (
    playbackSpeed: number
  ): Promise<boolean | undefined> => {
    if (Platform.OS === 'android') {
      console.warn(
        `[Player ${this.nativeId}] Method canPlayAtPlaybackSpeed is not available for Android. Only iOS and tvOS devices.`
      );
      return undefined;
    }
    return (
      (await PlayerModule.canPlayAtPlaybackSpeed(
        this.nativeId,
        playbackSpeed
      )) ?? false
    );
  };

  private maybeInitDecoderConfig = () => {
    if (this.config?.playbackConfig?.decoderConfig == null) {
      return;
    }
    if (Platform.OS === 'ios') {
      return;
    }

    this.decoderConfig = new DecoderConfigBridge(
      this.config.playbackConfig.decoderConfig
    );
    this.decoderConfig.initialize();
  };
}

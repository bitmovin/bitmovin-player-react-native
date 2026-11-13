import type { EventSubscription } from 'expo-modules-core';
import type { PlayerEventMap, EventCallbacks } from './native/eventMap';
import { Platform } from 'react-native';
import PlayerModule, { SharedPlayer } from './modules/playerModule';
import { legacyPlayerRegistry } from './nativeInstanceRegistry';
import type { SourceConfig } from './source';
import { Source } from './source';
import type { AudioTrack } from './audioTrack';
import type { SubtitleTrack } from './subtitleTrack';
import type { OfflineContentManager, OfflineSourceOptions } from './offline';
import type { Thumbnail } from './thumbnail';
import { AnalyticsApi } from './analytics/analyticsApi';
import type { PlayerConfig } from './playerConfig';
import type { AdItem } from './advertising';
import { BufferApi } from './bufferApi';
import { MediaControlsApi } from './mediaControlsApi';
import type { VideoQuality } from './media';
import { PlaylistApi } from './playlist';
import { validatePlaylistConfig } from './playlist/validatePlaylistConfig';
import type { PlaylistConfig } from './playlist';

/**
 * Loads, controls and renders audio and video content represented through {@link Source}s. A player
 * instance can be created via the {@link usePlayer} hook and will idle until one or more {@link Source}s are
 * loaded. Once {@link Player.load} or {@link Player.loadSource} is called, the player becomes active and initiates necessary downloads to
 * start playback of the loaded source(s).
 *
 * Can be attached to {@link PlayerView} component in order to use Bitmovin's Player Web UI.
 * @see PlayerView
 */
export class Player {
  /** @internal Native peer used by the view and runtime API adapters. */
  readonly native!: SharedPlayer;
  private sources = new Set<Source>();
  // Retains offline configuration callbacks while its SDK source is loaded.
  declare private offline?: OfflineContentManager;

  constructor(readonly config: PlayerConfig = {}) {
    const alias = legacyPlayerRegistry.get(config.nativeId);
    if (alias) return alias;
    this.native = new SharedPlayer(config, config.analyticsConfig);
    this.nativeId = legacyPlayerRegistry.register(config.nativeId, this);
    this.buffer = new BufferApi(this);
    this.mediaControls = new MediaControlsApi(this);
    this.playlist = new PlaylistApi(this);
    this.analytics = config.analyticsConfig
      ? new AnalyticsApi(this)
      : undefined;
    if (
      config.advertisingConfig?.ima?.beforeInitialization &&
      !PlayerModule.isGoogleImaEnabled
    )
      console.warn(
        'advertisingConfig.ima.beforeInitialization is ignored because Google IMA is disabled. Set features.googleIMA to true in the Bitmovin config plugin and rebuild the native app. See the "Google IMA" section of the bitmovin-player-react-native README.'
      );
  }

  /** User-defined compatibility ID, or a generated UUIDv4. */
  declare readonly nativeId: string;

  /**
   * Whether `destroy()` has been called on this wrapper.
   */
  isDestroyed = false;
  /**
   * Most recent source passed to {@link loadSource}.
   * @deprecated Use {@link getSource} to query the active native source after playlist transitions.
   */
  source?: Source;
  /**
   * Provides access to the native playlist.
   * @experimental
   */
  declare readonly playlist: PlaylistApi;
  /**
   * The `AnalyticsApi` for interactions regarding the `Player`'s analytics.
   *
   * `undefined` if the player was created without analytics support.
   */
  readonly analytics?: AnalyticsApi;
  /**
   * The {@link BufferApi} for interactions regarding the buffer.
   */
  declare readonly buffer: BufferApi;
  /**
   * The {@link MediaControlsApi} for interactions regarding the Player's media controls integration.
   *
   * @platform iOS/tvOS
   */
  declare readonly mediaControls: MediaControlsApi;

  /**
   * Destroys the native `Player` and releases all of its allocated resources.
   */
  destroy = async (): Promise<void> => {
    this.isDestroyed = true;
    legacyPlayerRegistry.remove(this.nativeId, this);
    await this.native.destroy();
    this.sources.clear();
    this.offline = undefined;
  };

  /**
   * Loads a new {@link Source} from `sourceConfig` into the player.
   */
  load = (sourceConfig: SourceConfig): Promise<void> =>
    this.loadWithWarning(async () =>
      this.submitSource(new Source(sourceConfig))
    );

  /**
   * Loads the downloaded content from {@link OfflineContentManager} into the player.
   */
  loadOfflineContent = async (
    manager: OfflineContentManager,
    options?: OfflineSourceOptions
  ): Promise<void> => {
    await manager.initialize();
    if (
      (await PlayerModule.loadOfflineContent(
        this.native,
        manager.nativeId,
        options
      )) !== false
    ) {
      this.sources = new Set();
      this.offline = manager;
    }
  };

  /**
   * Loads the given {@link Source} into the player.
   */
  loadSource = (source: Source): Promise<void> =>
    this.loadWithWarning(() => this.submitSource(source));

  private submitSource = async (source: Source): Promise<void> => {
    this.source = source;
    await this.native.loadSource(source.native);
    this.sources = new Set([source]);
    this.offline = undefined;
  };

  /**
   * Queries the currently active native source, including after playlist transitions.
   * Reuses the original Source while it is reachable; adopts SDK-created sources on first query.
   */
  getSource = async (): Promise<Source | undefined> => {
    const source = await this.native.getSource(
      [...this.sources].map((source) => source.native)
    );
    if (!source) return undefined;
    const owner = Source.fromNative(source);
    this.retainSource(owner);
    return owner;
  };

  /**
   * Loads a playlist. Resolution means the SDK accepted the call; observe Ready for playback readiness.
   * The native SDK controls validation, preloading, replay and transitions.
   * @experimental
   */
  loadPlaylist = (config: PlaylistConfig): Promise<void> =>
    this.loadWithWarning(async () => {
      validatePlaylistConfig(config);
      await this.native.loadPlaylist(
        config.sources.map((source) => source.native),
        config.options
      );
      this.sources = new Set(config.sources);
      this.offline = undefined;
    });

  private loadWithWarning = (submit: () => Promise<void>): Promise<void> => {
    const loading = submit();
    void loading.catch((error: unknown) => {
      const reason = error instanceof Error ? error.message : String(error);
      console.warn(
        `[Player ${this.nativeId}] The load failed and has no effect: ${reason}`
      );
    });
    return loading;
  };

  /**
   * Subscribes to native events, even without a PlayerView. For example,
   * `await player.on('play', listener)`.
   * Use `event` to listen to all supported native object events.
   * Await registration before triggering events. Call `remove()` on the resolved
   * subscription or use off(event, listener) to stop listening.
   */
  on = async <Name extends keyof PlayerEventMap>(
    event: Name,
    listener: EventCallbacks<PlayerEventMap>[Name]
  ): Promise<EventSubscription> => this.native.addListener(event, listener);

  /** Stops a listener previously registered with on for this event. */
  off = <Name extends keyof PlayerEventMap>(
    event: Name,
    listener: EventCallbacks<PlayerEventMap>[Name]
  ): void => this.native.removeListener(event, listener);

  /** @internal Keeps callback peers available while this SDK playback session owns their sources. */
  retainSource = (source: Source): void => {
    this.sources.add(source);
  };

  /** @internal Queries owned source handles without a source-ID registry. */
  get knownSources(): Source[] {
    return [...this.sources];
  }

  /**
   * Unloads all {@link Source}s from the player.
   */
  unload = async (): Promise<void> => {
    await PlayerModule.unload(this.native);
    this.sources.clear();
    this.offline = undefined;
  };

  /**
   * Starts or resumes playback after being paused. Has no effect if the player is already playing.
   */
  play = (): Promise<void> => PlayerModule.play(this.native);

  /**
   * Pauses the video if it is playing. Has no effect if the player is already paused.
   */
  pause = (): Promise<void> => PlayerModule.pause(this.native);

  /**
   * Seeks to the given playback time specified by the parameter `time` in seconds. Must not be
   * greater than the total duration of the video. Has no effect when watching a live stream since
   * seeking is not possible.
   *
   * @param time - The time to seek to in seconds.
   */
  seek = (time: number): Promise<void> => PlayerModule.seek(this.native, time);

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
  timeShift = (offset: number): Promise<void> =>
    PlayerModule.timeShift(this.native, offset);

  /**
   * Mutes the player if an audio track is available. Has no effect if the player is already muted.
   */
  mute = (): Promise<void> => PlayerModule.mute(this.native);

  /**
   * Unmutes the player if it is muted. Has no effect if the player is already unmuted.
   */
  unmute = (): Promise<void> => PlayerModule.unmute(this.native);

  /**
   * Sets the player's volume between 0 (silent) and 100 (max volume).
   *
   * @param volume - The volume level to set.
   */
  setVolume = (volume: number): Promise<void> =>
    PlayerModule.setVolume(this.native, volume);

  /**
   * @returns The player's current volume level.
   */
  getVolume = (): Promise<number> => PlayerModule.getVolume(this.native);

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
  getCurrentTime = (
    mode: 'relative' | 'absolute' = 'absolute'
  ): Promise<number> => PlayerModule.getCurrentTime(this.native, mode);

  /**
   * @returns The total duration in seconds of the current video or INFINITY if it’s a live stream.
   */
  getDuration = (): Promise<number> => PlayerModule.getDuration(this.native);

  /**
   * @returns `true` if the player is muted.
   */
  isMuted = (): Promise<boolean> => PlayerModule.isMuted(this.native);

  /**
   * @returns `true` if the player is currently playing, i.e. has started and is not paused.
   */
  isPlaying = (): Promise<boolean> => PlayerModule.isPlaying(this.native);

  /**
   * @returns `true` if the player has started playback but it's currently paused.
   */
  isPaused = (): Promise<boolean> => PlayerModule.isPaused(this.native);

  /**
   * @returns `true` if the displayed video is a live stream.
   */
  isLive = (): Promise<boolean> => PlayerModule.isLive(this.native);

  /**
   * @platform iOS
   * @returns `true` when media is played externally using AirPlay.
   */
  isAirPlayActive = async (): Promise<boolean> => {
    if (Platform.OS === 'android') {
      console.warn(
        'Method isAirPlayActive is not available for Android. Only iOS devices.'
      );
      return false;
    }
    return (await PlayerModule.isAirPlayActive(this.native)) ?? false;
  };

  /**
   * @platform iOS
   * @returns `true` when AirPlay is available.
   */
  isAirPlayAvailable = async (): Promise<boolean> => {
    if (Platform.OS === 'android') {
      console.warn(
        'Method isAirPlayAvailable is not available for Android. Only iOS devices.'
      );
      return false;
    }
    return (await PlayerModule.isAirPlayAvailable(this.native)) ?? false;
  };

  /**
   * Displays the system AirPlay route selection menu, allowing the user to pick
   * an AirPlay target for the current playback.
   *
   * @platform iOS
   */
  showAirPlayTargetPicker = async (): Promise<void> => {
    if (Platform.OS !== 'ios' || Platform.isTV) {
      console.warn(
        'Method showAirPlayTargetPicker is only available on iOS (not Android/tvOS).'
      );
      return;
    }
    await PlayerModule.showAirPlayTargetPicker(this.native);
  };

  /**
   * @returns The currently selected audio track or `null`.
   */
  getAudioTrack = (): Promise<AudioTrack | null> =>
    PlayerModule.getAudioTrack(this.native);

  /**
   * @returns An array containing {@link AudioTrack} objects for all available audio tracks.
   */
  getAvailableAudioTracks = (): Promise<AudioTrack[]> =>
    PlayerModule.getAvailableAudioTracks(this.native);

  /**
   * Sets the audio track to the ID specified by trackIdentifier. A list can be retrieved by calling getAvailableAudioTracks.
   *
   * @param trackIdentifier - The {@link AudioTrack.identifier} to be set.
   */
  setAudioTrack = (trackIdentifier: string): Promise<void> =>
    PlayerModule.setAudioTrack(this.native, trackIdentifier);

  /**
   * @returns The currently selected {@link SubtitleTrack}, or `null` when subtitles are disabled.
   */
  getSubtitleTrack = (): Promise<SubtitleTrack | null> =>
    PlayerModule.getSubtitleTrack(this.native);

  /**
   * @returns An array containing SubtitleTrack objects for all available subtitle tracks.
   * The SDK's Off placeholder is not included.
   */
  getAvailableSubtitles = (): Promise<SubtitleTrack[]> =>
    PlayerModule.getAvailableSubtitles(this.native);

  /**
   * Sets the subtitle track to the ID specified by trackIdentifier. A list can be retrieved by calling getAvailableSubtitles.
   * Pass `undefined` to disable subtitles.
   *
   * @param trackIdentifier - The {@link SubtitleTrack.identifier} to be set.
   */
  setSubtitleTrack = (trackIdentifier: string | undefined): Promise<void> =>
    PlayerModule.setSubtitleTrack(this.native, trackIdentifier);

  /**
   * Dynamically schedules the {@link AdItem} for playback.
   * Has no effect if there is no active playback session.
   *
   * @param adItem - Ad to be scheduled for playback.
   *
   */
  scheduleAd = (adItem: AdItem): Promise<void> =>
    PlayerModule.scheduleAd(this.native, adItem);

  /**
   * Skips the current ad.
   * Has no effect if the current ad is not skippable or if no ad is being played back.
   *
   * Also dismisses a visible pause ad. The main content stays paused.
   *
   */
  skipAd = (): Promise<void> => PlayerModule.skipAd(this.native);

  /**
   * @returns `true` while an ad is being played back or when main content playback has been paused for ad playback.
   * `false` while a pause ad is shown.
   *
   */
  isAd = (): Promise<boolean> => PlayerModule.isAd(this.native);

  /**
   * The current time shift of the live stream in seconds. This value is always 0 if the active {@link Source} is not a
   * live stream or no sources are loaded.
   */
  getTimeShift = (): Promise<number> => PlayerModule.getTimeShift(this.native);

  /**
   * The limit in seconds for time shifting. This value is either negative or 0 and it is always 0 if the active
   * {@link Source} is not a live stream or no sources are loaded.
   */
  getMaxTimeShift = (): Promise<number> =>
    PlayerModule.getMaxTimeShift(this.native);

  /**
   * Sets the upper bitrate boundary for video qualities. All qualities with a bitrate
   * that is higher than this threshold will not be eligible for automatic quality selection.
   *
   * Can be set to `null` for no limitation.
   */
  setMaxSelectableBitrate = async (bitrate: number | null): Promise<void> => {
    await PlayerModule.setMaxSelectableBitrate(this.native, bitrate || -1);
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
  getThumbnail = (time: number): Promise<Thumbnail | null> =>
    PlayerModule.getThumbnail(this.native, time);

  /**
   * Whether casting to a cast-compatible remote device is available. {@link CastAvailableEvent} signals when
   * casting becomes available.
   *
   */
  isCastAvailable = (): Promise<boolean> =>
    PlayerModule.isCastAvailable(this.native);

  /**
   * Whether video is currently being casted to a remote device and not played locally.
   *
   */
  isCasting = (): Promise<boolean> => PlayerModule.isCasting(this.native);

  /**
   * Initiates casting the current video to a cast-compatible remote device. The user has to choose to which device it
   * should be sent.
   *
   */
  castVideo = (): Promise<void> => PlayerModule.castVideo(this.native);

  /**
   * Stops casting the current video. Has no effect if {@link Player.isCasting} is `false`.
   *
   */
  castStop = (): Promise<void> => PlayerModule.castStop(this.native);

  /**
   * Returns the currently selected video quality.
   * @returns The currently selected video quality.
   */
  getVideoQuality = (): Promise<VideoQuality> =>
    PlayerModule.getVideoQuality(this.native);

  /**
   * Returns an array containing all available video qualities the player can adapt between.
   * @returns An array containing all available video qualities the player can adapt between.
   */
  getAvailableVideoQualities = (): Promise<VideoQuality[]> =>
    PlayerModule.getAvailableVideoQualities(this.native);

  /**
   * Sets the video quality.
   * @platform Android
   *
   * @param qualityId value obtained from {@link VideoQuality}'s `id` property, which can be obtained via `Player.getAvailableVideoQualities()` to select a specific quality. To use automatic quality selection, 'auto' can be passed here.
   */
  setVideoQuality = async (qualityId: string): Promise<void> => {
    if (Platform.OS !== 'android') {
      console.warn(
        'Method setVideoQuality is not available for iOS and tvOS devices. Only Android devices.'
      );
      return;
    }
    await PlayerModule.setVideoQuality(this.native, qualityId);
  };

  /**
   * Sets the playback speed of the player. Fast forward, slow motion and reverse playback are supported.
   * @remarks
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
  setPlaybackSpeed = (playbackSpeed: number): Promise<void> =>
    PlayerModule.setPlaybackSpeed(this.native, playbackSpeed);

  /**
   * @see {@link setPlaybackSpeed} for details on which values playback speed can assume.
   * @returns The player's current playback speed.
   */
  getPlaybackSpeed = (): Promise<number> =>
    PlayerModule.getPlaybackSpeed(this.native);

  /**
   * Checks the possibility to play the media at specified playback speed.
   * @param playbackSpeed - The playback speed to check.
   * @returns `true` if it's possible to play the media at the specified playback speed, otherwise `false`. On Android it always returns `undefined`.
   * @platform iOS/tvOS
   */
  canPlayAtPlaybackSpeed = async (
    playbackSpeed: number
  ): Promise<boolean | undefined> => {
    if (Platform.OS === 'android') {
      console.warn(
        'Method canPlayAtPlaybackSpeed is not available for Android. Only iOS and tvOS devices.'
      );
      return undefined;
    }
    return (
      (await PlayerModule.canPlayAtPlaybackSpeed(this.native, playbackSpeed)) ??
      false
    );
  };
}

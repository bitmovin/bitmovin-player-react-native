# Changelog

## [Unreleased]

### Added

- Android: `TweaksConfig.minForwardBufferLevelForQualityIncrease` to configure the minimum buffer duration in seconds required to switch to a higher quality

### Fixed

- A source whose DRM initialization failed keeping the failed DRM config and its event subscriptions until the source was destroyed
- `Player.loadSource()` and `Player.loadPlaylist()` causing an uncaught promise rejection when the load fails before it starts, e.g. because a source cannot be initialized or is attached to another player. A warning is logged instead

### Changed

- Update Bitmovin's native Android SDK version to [`3.178.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31780)
- Update Bitmovin's native iOS SDK version to [`3.132.1`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31321)
- `PlaylistApi.remove()` and `PlaylistApi.removeAt()` log a warning when they have no effect, e.g. for the active source. On iOS, the reason was only logged to the Xcode console before

- Keep `Player.off(event, listener)` and `Source.off(event, listener)` for removing object-event listeners. The subscription returned by `on` can also be removed directly.

- Keep native SharedObject ownership behind the public Player, Source, OfflineContentManager, CustomMessageHandler and runtime helper APIs. Their methods remain bound when passed as callbacks.
- Reuse the original Player and OfflineContentManager instances when constructing aliases with the same `nativeId`.
- Return a native-submission Promise from `CustomMessageHandler.sendMessage`.
- Source queries preserve the original Source object and configuration while it remains reachable. SDK-created sources are adopted on their first query

#### Breaking changes

- Configure callback functions before constructing a Player, Source, OfflineContentManager or custom message handler. Callbacks are captured once and invoked as standalone functions; use closures or bound functions for application state. Return the processed value; `ImaAdvertisingConfig.beforeInitialization` can return a settings patch, while returning `void` is not supported
- Remove the callback-forwarding methods `CustomMessageHandler.receivedSynchronousMessage` and `receivedAsynchronousMessage`. Provide the callbacks through `CustomMessageHandlerProps` instead
- Remove `Player.initialize()`, `Source.initialize()`, `OfflineContentManager.initialize()` and their `isInitialized` flags. Constructors create the native SharedObject immediately; the first SDK operation or PlayerView attachment creates SDK resources automatically. SDK creation failures reject that operation
- Guard the optional `SourceUnloadedEvent.source` field. Android Player subscriptions and PlayerView events do not identify the unloaded Source; Source subscriptions include its snapshot. iOS provides it on all subscription paths
- Pass `NetworkConfig` and `DrmConfig` objects directly; the configuration-only `Network` and `Drm` wrapper classes have been removed
- Check `source.config.drmConfig` for DRM configuration. `source.drm` is now an always-present, read-only property exposing runtime APIs, including for clear content. Move standalone `Drm.fairplay` usage to `source.drm.fairplay`
- Remove calls to `Source.destroy()` and reads of `Source.isDestroyed`. Source cleanup is automatic, and a Source remains reusable after its Player is destroyed
- Retain and reuse Source instances directly. `Source.nativeId`, `SourceConfig.nativeId`, and ID-based Source aliasing are no longer supported
- Keep a Player or OfflineContentManager instance alive while using its compatibility ID. Keeping only its `nativeId` no longer retains the underlying resources; later ID-based construction can create a new instance
- iOS: Configure alternative casting sources with `PlayerConfig.remoteControlConfig.prepareSource(type, sourceConfig)` instead of `Source.remoteControl` or `SourceRemoteControlConfig`. Return an alternative `SourceConfig`, or `null`/`undefined` to keep the original source
- Android: Update `Event.name` comparisons from `onActive`/`onInactive` to `onPlayerActive`/`onPlayerInactive`, matching iOS. The PlayerView callback prop names are unchanged

#### Other changes

- Fix the Skip Ad and Suspend buttons in the examples

- Attach PlayerView bindings after its native host is registered, avoiding early view-reference lookup failures

- Android: Release pending media-session service bindings and ignore stale connection callbacks after Player destruction

- Android: Use Expo 57's Gradle plugin. For apps without root-project SDK overrides, the library's default compile SDK increases from API 34 to 36 and its default target SDK increases from API 35 to 36

- Android: Retain loaded content without adding properties to the native SharedRef, allowing source loading and cleanup to complete

- Player commands such as `play()`, `load()`, and `destroy()`, and `Source.setMetadata()` now return `Promise<void>`, allowing callers to await the native call and catch failures. Playback readiness still uses events. Fire-and-forget calls remain supported; strict Promise linting may require an explicit `await` or `void`
- Player, Source, and OfflineContentManager constructors create their native SharedObjects synchronously. SDK resources are created on the first native operation and reused after successful creation. `new Player()` remains valid and uses native SDK defaults
- Preserve five-second waits for Android synchronous DRM and custom-message callbacks. Other synchronous callbacks, including iOS, keep their 250 ms bound; asynchronous HTTP preprocessing has no bridge deadline. Reaching a deadline logs an error and retains the existing result fallback
- iOS: Bitmovin Advertising Module ad subtitles now follow the subtitle selected for the main content and remain off when main-content subtitles are off, instead of using the ad manifest's default subtitle track
- Offline download requests accepted by the native SDK are no longer rejected by extra bitrate or download-state checks
- Android: Source creation and analytics failures now expose the original SDK error instead of a generic binding error
- Android: Multiple OfflineContentManager wrappers with the same legacy ID now share creation without duplicate-initialization errors

### Added

- Add experimental native playlist loading, source queries, mutation, cross-source seeking, replay options, and playlist events

- `Player.on` and `Source.on` for asynchronous subscriptions to native object events, including without a mounted `PlayerView`

- iOS: Play VMAP ad tags with the Bitmovin Advertising Module (`AdSourceType.BITMOVIN`) without enabling Google IMA, matching Android
- Use `PlayerView.onPlayerInactive` to detect when the active playback session ends
- Android: Use `onPlaybackSpeedChanged` to observe playback speed changes, matching iOS

### Fixed

- Publish replacement PlayerView refs only after the current native attachment succeeds.

- Android: Fix `Player.getSource()` after loading offline content before constructing a `Source`.

- Android: Rebind subtitles and picture-in-picture controls when replacing the Player of a mounted PlayerView.

- iOS: Reset `setMaxSelectableBitrate(null)` to the SDK's unlimited value without an unsigned-integer trap.
- Preserve `ReplayMode.Playlist` and `ReplayMode.LastSource` as deprecated aliases for `PLAYLIST` and `LAST_SOURCE`.

- Android: Include the owning Source metadata in `Source.on('sourceUnloaded')` events
- Android: Reject loading a Source attached to another Player before unloading the current session, leaving the Player usable for later loads
- Android: Stop adding `com.google.android.gms.permission.AD_ID` when Google IMA is disabled. Apps that use the advertising ID, for example through analytics, may need to add `com.google.android.gms:play-services-ads-identifier` to their own dependencies

- Android: Compile IMA callbacks from one common implementation and detect the optional SDK at runtime. The IMA feature flag controls adding its runtime dependency; an SDK supplied by the host app is also detected

- iOS: Include configured Source metadata in playlist event payloads before the Source is prepared

- Complete pending HTTP preprocessing with its original request or response when the owning Player is destroyed, including when a JavaScript callback never settles

- Android: Apply initial fullscreen requests to custom handlers even when they already report the requested state

- Keep PlayerView unmounted when Player creation fails without producing additional unhandled Promise rejections
- iOS: Keep FairPlay license renewal available on Source handles returned by player and playlist queries
- Deliver `PlayerView` playback and source callbacks through the attached Player's public event API

- iOS: Invalid source, analytics, and offline configuration now throws from the constructor. Failed offline manager creation rejects the native operation
- iOS: Avoid inconsistent HTTP preprocessing results when the native SDK processes requests and responses concurrently
- Allow abandoned offline managers and custom UI handlers to be collected even when native code retains their callback forwarders
- iOS: Preserve metadata set before loading a Source and return it from `Source.metadata()`
- Catch missing Source or OfflineContentManager configuration and missing `SourceConfig.type` during TypeScript checking. These inputs were already invalid at runtime; valid configurations are unchanged
- Android: `Source.loadingState()` now returns a `LoadingState` value instead of a state name
- Android: Deliver `PlayerView.onPlayerActive` when a playback session becomes active

### Deprecated

- Prefer retaining and reusing Player and OfflineContentManager instances over constructing aliases with `nativeId`. The configuration option is deprecated; ID-based construction remains supported

### Internal

- Pass original configuration functions to native code without callback tokens or a JavaScript dispatcher
- Use Expo SharedObjects for native ownership and callbacks, with weak TypeScript registries only for legacy ID-based construction
- Configuration wrappers and API helpers no longer need separate initialization, destruction, or binding IDs. Runtime helpers remain available through `player.buffer`, `player.analytics`, `player.mediaControls`, and `source.drm`; their constructors are internal
- Repeated destruction and calls after destruction now follow native SDK behavior instead of wrapper no-ops or placeholder values

## [1.31.0] - 2026-11-12

### Added

- iOS: Support for VMAP ad tags with the Bitmovin Advertising Module (`AdSourceType.BITMOVIN`), included in native iOS SDK `3.131.0`. VMAP no longer requires Google IMA on iOS, matching Android
- Android: `onPlaybackSpeedChanged` event to indicate playback speed changes. The event is already available in iOS
- `onPlayerInactive` event prop on `PlayerView` to indicate when the active playback session ends and the player becomes inactive
- Experimental playlist support via `Player.loadPlaylist`, `Player.playlist` and the `onPlaylistTransition`, `onSourceAdded` and `onSourceRemoved` events. On iOS, playlists support HLS, progressive and `movpkg` sources
- `EventSource.nativeId` to map sources in event payloads to their `Source` instances
- `Player.on`/`Player.off` and `Source.on`/`Source.off` to receive player and source events independently of a `PlayerView`

### Fixed

- Android: **Breaking change:** `PlayerActive` and `PlayerInactive` events being named `onActive` and `onInactive` instead of `onPlayerActive` and `onPlayerInactive`, as on iOS. Apps comparing `Event.name`, e.g. in `onEvent`, must use the new names.
- Android: `Source.loadingState()` returning the state name instead of a `LoadingState` value
- Android: `onPlayerActive` not being emitted
- Android: `com.google.android.gms.permission.AD_ID` being added to apps with Google IMA disabled, which makes Google Play require an advertising ID declaration. Apps with Google IMA disabled that rely on the advertising ID, e.g. through an analytics SDK, may need to add `com.google.android.gms:play-services-ads-identifier` to their own dependencies
- iOS: Data race in `NetworkConfig` HTTP request and response preprocessing now that the native SDK invokes the callbacks on a background thread
- Android: A player being unable to load any source after loading a source attached to another player
- iOS: Crash when loading a source attached to another player via `Player.loadSource()`
- A source destroyed while it was initializing, e.g. by `Source.destroy()` right after `Player.loadSource()`, being created natively afterwards and keeping its DRM config

### Changed

- Update Bitmovin's native Android SDK version to [`3.174.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31740)
- iOS: Bitmovin Advertising Module ads no longer start with the subtitle track marked as default in the ad manifest. The ad subtitle now follows the subtitle selected for the main content, and stays off if the main content subtitles are off. This comes with native iOS SDK `3.131.0`
- Update Bitmovin's native iOS SDK version to [`3.131.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31310)
- **Breaking change:** `SourceUnloadedEvent.source` is now optional. Android does not provide it for events received via `Player.on` or the `PlayerView` event props, as the native event does not carry the source. It is provided for events received via `Source.on`.
- `PlayerView` event props are delivered through the player's event subscriptions on all platforms. The order of fullscreen and picture-in-picture events relative to player events can differ slightly. On Android, events emitted right after loading (e.g. `onPlayerActive`) are no longer lost, and two `PlayerView`s showing the same player now both receive the events. On iOS, `onEvent` now only receives the events of the documented `PlayerView` props, instead of every event of the native player.
- **Breaking change:** Replace the `Player.source` property with `Player.getSource()`, which returns the currently active source of the native player
- `Player.destroy()` destroys every source the player was the last to load or add to its playlist, including ones it no longer plays, instead of only the source loaded last. Sources loaded into another player since, or removed via `PlaylistApi.remove` or `PlaylistApi.removeAt`, are not destroyed

### Known Issues

- Sources that left a player through `Player.unload()` or a later load stay allocated until the player is destroyed. Sources removed via `PlaylistApi.remove` or `PlaylistApi.removeAt` must be destroyed via `Source.destroy()` once they are no longer needed
- `Source.on` listeners do not receive the final `sourceUnloaded` of a source that `Player.destroy()` destroys, as the source is destroyed before the native player unloads it. `Player.on` listeners and the `PlayerView` `onSourceUnloaded` prop receive it for the active source

## [1.30.0] - 2026-10-29

### Changed

- **Breaking change:** Google IMA is now disabled by default on Android, iOS, and tvOS. Apps that use IMA ad sources must set `features.googleIMA: true`, rerun Expo prebuild, and rebuild the native app. Bitmovin Advertising Module and ordinary playback do not require Google IMA. See [Google IMA](README.md#google-ima) for migration steps.
- Android: The Expo config plugin now enables core library desugaring only when `features.googleIMA` is `true`, as the Android SDK only requires it for Google IMA. Apps that rely on desugaring for other reasons need to enable it in their own `app/build.gradle`.
- Update Bitmovin's native iOS SDK version to [`3.129.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31290)
- Update Expo SDK version to `57.0.30`

### Fixed

- iOS: Fix playback failing when HTTP response preprocessing is enabled with Expo SDK 57
- Complete HTTP preprocessing with the original request or response when a user callback throws, and avoid retrying failed native completion calls
- Wait for native player listeners before calling `onPlayerViewReady` to avoid losing events when loading from the callback.

## [1.29.0] - 2026-10-20

### Added

- Experimental support for pause ads, shown while playback is paused
  - Schedule an `AdItem` with `position` `"pause"` and `AdSourceType.BITMOVIN` sources
  - `NonLinearAdStartedEvent`, `NonLinearAdSkippedEvent` and `NonLinearAdFinishedEvent` to signal when a pause ad is shown, skipped or finished
  - See the native guides for more information:
    - [Pause ads on Android](https://developer.bitmovin.com/playback/docs/pause-ads-android)
    - [Pause ads on iOS](https://developer.bitmovin.com/playback/docs/pause-ads-ios)

### Changed

- Update Bitmovin's native iOS SDK version to [`3.128.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31280)
- Update Bitmovin's native Android SDK version to [`3.170.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31700)
- Android: `AdConfig.replaceContentDuration` is now `NaN` instead of missing when it doesn't apply, matching iOS
- Android: Update the pinned `okhttp-urlconnection` dependency version to `5.5.0` to match the `okhttp` version used by the Android SDK
- Android: The Expo config plugin now raises the app's Kotlin Gradle plugin version to at least `2.2.21` and `compileSdkVersion` to at least `37`, as required by the Android SDK's dependencies. Apps that don't use the config plugin need to apply these settings manually.
- **Breaking change:** Update Expo SDK to `57.0.27` and React Native to `0.86.3`
  - Minimum supported Expo SDK version is now `57`
  - Minimum supported React Native version is now `0.86.3`
  - Minimum supported iOS/tvOS version is now `16.4`
  - Apps using older Expo or React Native versions must upgrade to these minimums before updating this SDK. Follow the [Expo upgrade guide](https://docs.expo.dev/workflow/upgrading-expo-sdk-walkthrough/) for the migration steps appropriate to your application.
  - Android: Apps using `react-native-screens` should use version `4.29.0` or newer, instead of the `4.26` version bundled with Expo SDK 57. With older versions, touches on screens covered by the player screen stop working after entering and exiting Picture in Picture ([react-native-screens#4760](https://github.com/software-mansion/react-native-screens/pull/4760)). Expo users should also add `react-native-screens` to `expo.install.exclude` to suppress the version warning, then rebuild the native app.

## [1.28.0] - 2026-10-08

### Added

- Android: `PlaybackConfig.isTunneledPlaybackEnabled` to enable tunneled playback on supported devices

### Changed

- Update Bitmovin's native iOS SDK version to [`3.126.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31260)

### Fixed

- Android: Playback continuing in the background after closing the Picture-in-Picture window while background playback is enabled

## [1.27.1] - 2026-10-02

### Fixed

- iOS: Prevent duplicate SPM framework signatures from causing Xcode archives to fail

## [1.27.0] - 2026-10-01

### Added

- Android and iOS/tvOS: Introduce `AnalyticsConfig.retryPolicy` to configure retry behavior and support offline analytics tracking

### Changed

- iOS: **Breaking change:** Migrate Player and Google IMA dependencies to Swift Package Manager (SPM). Apps using Expo prebuild must rerun it after upgrading. Apps maintained without prebuild must set `BITMOVIN_APPLE_PLATFORM` before `pod install` and add the SPM packages to the application target. See the [migration guide](docs/ios-dependencies.md) for details.
- Update Bitmovin's native iOS SDK version to [`3.125.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31250)
- Android: Fix version conflicts resulting in a RuntimeException by manually pinning the `okhttp-urlconnection` dependency version to `5.3.2`

### Known Issues

- iOS: Xcode archives may fail because duplicate SPM framework signatures cannot be copied to the archive's `Signatures` directory. See the [temporary workaround](docs/ios-dependencies.md#xcode-archive-failures-with-version-1270).

## [1.26.0] - 2026-09-11

### Added

- Android: Expose `bitmapHeight` on `CueEnterEvent` and `CueExitEvent` cue `layout` for image-based TTML/IMSC subtitle cues

### Changed

- Update Bitmovin's native Android SDK version to [`3.165.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31650)
- Update Bitmovin's native iOS SDK version to [`3.121.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31210)

## [1.25.0] - 2026-08-13

### Changed

- Update Bitmovin's native Android SDK version to [`3.162.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31620)
- Update Bitmovin's native iOS SDK version to [`3.120.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31200)

### Fixed

- iOS: Prevent startup crashes when Google Cast is not configured

## [1.24.0] - 2026-07-31

### Added

- iOS/tvOS: Expose cue metadata on `CueEnterEvent` and `CueExitEvent` via `html`, `cea608Position`, and native cue `layout` or `region` metadata when available
- iOS/tvOS: `Player.mediaControls` namespace of type `MediaControlsApi` to dynamically query, enable or disable Bitmovin Player's media controls integration via `MediaControlsApi.isEnabled` and `MediaControlsApi.setEnabled`

### Changed

- Cue layout no longer emits empty `layout` objects or uses `'auto'` for `line`, `position`, or `positionAlign`; automatic or unset placement is now represented by omitting these fields

## [1.23.0] - 2026-07-28

### Added

- Android and iOS/tvOS: Expose `VideoQuality.colorInfo.dynamicRange` (`sdr`, `hdr`, `unknown`) via the new `DynamicRange` enum

### Changed

- Update Bitmovin's native iOS SDK version to [`3.118.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31180)
- Update Bitmovin's native Android SDK version to [`3.160.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31600)

## [1.22.0] - 2026-07-23

### Added

- `PlayerViewProps.onPlayerViewReady` callback fired once after the player is initialized and the native view is mounted

### Changed

- Update Bitmovin's native Android SDK version to [`3.159.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31590)
- Update Bitmovin's native iOS SDK version to [`3.117.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31170)

## [1.21.0] - 2026-06-26

### Added

- Android: Expose normalized cue layout data on `CueEnterEvent` and `CueExitEvent` via `layout` (`line`, `lineAlign`, `position`, `positionAlign`, `size`, `textAlign`, `writingMode`) and `html`
- iOS: `Player.showAirPlayTargetPicker()` to display the system AirPlay route selection menu

### Fixed

- Android: Expo config plugin now enables core library desugaring independently from Cast and offline features

### Removed

- iOS: `TweaksConfig.updatesNowPlayingInfoCenter`. Use `MediaControlConfig.isEnabled` to control the Now Playing information instead

### Changed

- Update Bitmovin's native Android SDK version to [`3.155.1+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31551)
- Update Bitmovin's native iOS SDK version to [`3.115.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31150)

## [1.20.1] - 2026-06-12

### Fixed

- Android: Fix known limitation of `PictureInPictureEntered` and `PictureInPictureExited` events on Android <15

## [1.20.0] - 2026-05-29

### Added

- Android: `PictureInPictureEntered` and `PictureInPictureExited` player events
  - Known Limitation: On Android <15 the `PictureInPictureEntered` and `PictureInPictureExited` events are called before the `AppState` changed callback is called

### Changed

- Update Bitmovin's native Android SDK version to [`3.154.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31540)
- Update Bitmovin's native iOS SDK version to [`3.114.1`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31141)

### Fixed

- iOS: Expo config plugin no longer drops `NSLocalNetworkUsageDescription` from `Info.plist` when `features.googleCastSDK.ios` is configured as an object without an explicit `localNetworkUsageDescription`. The default description is now applied as a fallback, restoring local-network access required for Cast device discovery

## [1.19.0] - 2026-05-08

### Added

- Android: `AdvertisingConfig.shouldPlayAdBreak` callback to decide at runtime whether a scheduled ad break should play

### Changed

- Update Bitmovin's native iOS SDK version to [`3.113.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31130)
- Update Bitmovin's native Android SDK version to [`3.152.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31520)

## [1.18.0] - 2026-05-01

### Added

- `AdvertisingConfig.shouldLoadAdItem` callback to filter ad items before they are loaded
- iOS: `PictureInPictureConfig.shouldExitOnForeground` to automatically exit PiP mode when the app transitions to the foreground

### Changed

- Update Bitmovin's native Android SDK version to [`3.151.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31510)
- Update Bitmovin's native iOS SDK version to [`3.112.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31120)
- Android: Kotlin version to `2.2.20`
- Update Expo SDK version to `54.0.34`

## [1.17.0] - 2026-04-17

### Changed

- Update Bitmovin's native Android SDK version to [`3.149.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31490)
- Update Expo SDK version to `54.0.33` and React Native version to `0.81.5`
  - Minimum supported Expo SDK version is now `54`
  - Minimum supported React Native version is now `0.81.5`

## [1.16.0] - 2026-04-10

### Added

- Android: `PlayerView.isPictureInPictureEnabled` to enable or disable Picture in Picture availability dynamically after player initialization

### Changed

- `DebugConfig.setDebugLoggingEnabled` now also controls JS-side debug logging; `console.log` calls in the `Network` and `Drm` modules are suppressed unless debug logging is enabled
- Update Bitmovin's native iOS SDK version to [`3.111.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31110)

### Fixed

- Android: `OfflineDownloadRequest.minimumBitrate` not correctly parsed from React Native for offline rendition selection
- Android: Picture in Picture fragmented rendering when resizing the PiP window

## [1.15.0] - 2026-03-27

### Added

- Android: `PlaybackConfig.handleAudioFocus` to control whether the player pauses playback when audio focus is lost
- iOS: `PlayerView.isPictureInPictureEnabled` to enable or disable Picture in Picture availability dynamically after player initialization

### Changed

- Update Bitmovin's native iOS SDK version to [`3.110.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31100)

### Fixed

- iOS, tvOS: Error/Warning code not forwarded to the React Native bridge on error and warning events

## [1.14.0] - 2026-03-20

### Added

- `SourceConfig.cmcdConfig.isEnabled` to enable support for Common Media Client Data (CMCD) on iOS/tvOS 18+ (Android currently ignores `cmcdConfig`)

### Changed

- Update Bitmovin's native iOS SDK version to [`3.109.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31090)
- Update Bitmovin's native Android SDK version to [`3.146.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31460)

## [1.13.0] - 2026-03-13

### Changed

- Update Bitmovin's native Android SDK version to [`3.145.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31450)

## [1.12.0] - 2026-03-13

## [1.11.0] - 2026-03-05

### Added

- Support for streaming ads with the Bitmovin Advertising Module (BAM) via `AdSourceType.BITMOVIN` in `AdvertisingConfig` ad schedules. Note: on iOS, VMAP is currently not supported with BAM.

### Changed

- Update Bitmovin's native Android SDK version to [`3.144.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31440)
- Update Expo SDK version to `53.0.27`

## [1.10.0] - 2026-02-27

### Changed

- Update Bitmovin's native iOS SDK version to [`3.108.1`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31081)
- Update Bitmovin's native Android SDK version to [`3.143.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31430)
- Update Expo SDK version to `53.0.26`

### Fixed

- iOS, tvOS: defaultMetadata from analyticsConfig was not applied when initializing a player with analytics
- Correctly await DRM teardown before releasing OfflineContentManager native resources
- Android: stabilize PlayerView ownership handoff in RNPlayerViewManager during rapid view transitions (e.g. fullscreen/modal re-mounts) to avoid rendering instability

### Added

- Android: TweaksConfig option `enableDrmLicenseRenewRetry` to retry renewing a DRM license when the first renewal attempt fails
- Android/iOS: Expose `DeficiencyData` on error and warning events, providing additional diagnostic information such as the HTTP response body when a network request (e.g. DRM license) fails
- iOS, tvOS: `onFairplayLicenseAcquired` player event, providing the `contentKeyRequest` of the acquired FairPlay license
- iOS, tvOS: `Source.drm.fairplay.renewExpiringLicense` method to proactively renew an expiring FairPlay license using the `contentKeyRequest` from a `FairplayLicenseAcquiredEvent`

## [1.9.0] - 2026-02-13

### Changed

- Android/iOS: Bitmovin Player Web UI integration migrates to v4 (checkout [What's new in UI v4](https://developer.bitmovin.com/playback/docs/whats-new-in-ui-v4))
  - `WebUiConfig.variant` now resolves to v4 UIFactory names:
    - `SmallScreenUi` -> `bitmovin.playerui.UIFactory.buildSmallScreenUI`
    - `TvUi` -> `bitmovin.playerui.UIFactory.buildTvUI`
  - UIFactory v3 names were renamed in v4. For example:
    - `buildDefaultSmallScreenUI` / `buildModernSmallScreenUI` -> `buildSmallScreenUI`
    - `buildDefaultTvUI` / `buildModernTvUI` -> `buildTvUI`
  - If you have no UI customizations, no action is required; the new UI is used automatically
  - If you ship a custom v3 bundle (even if it still uses the legacy v3 factory names), [migrate to UI v4](https://developer.bitmovin.com/playback/reference/migration-guide-v3-to-v4) or set a legacy factory explicitly via `new CustomUi('<legacy UIFactory function>')` and keep loading the v3 bundle
- iOS: When re-attaching a different Player to an existing PlayerView, fullscreen and Picture-in-Picture are exited before the swap
- Update Bitmovin's native iOS SDK version to [`3.107.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31070)
- Update Bitmovin's native Android SDK version to [`3.141.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31410)

### Fixed

- Event handlers could fail to fire in some setups, notably on Android with Paper (old architecture)
- iOS: Re-attaching a new Player to an existing PlayerView now cleanly resets state
- iOS: some valid FairPlay configurations could fail during source loading with an "Unsupported URL" playback error

## [1.8.0] - 2026-02-03

### Changed

- Update Bitmovin's native Android SDK version to [`3.140.1+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31401)
- Update Bitmovin's native iOS SDK version to [`3.106.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31060)
- iOS: `appId` property from Expo config `Features.googleCastSDK.ios` object is now used to initialize Cast receiver application ID

### Fixed

- Android: Setup of custom `appId` and `messageNamespace` for casting

### Added

- Android: Expo config `Features.googleCastSDK.android` object properties `appId` and `messageNamespace`
- iOS: Expo config `Features.googleCastSDK.ios` object property `messageNamespace`
- Expo config `Features.googleCastSDK` object properties `appId` and `messageNamespace` (in case the Android and iOS properties are the same)

### Known Issues

- Event handlers can fail to fire in some setups, notably on Android with Paper (old architecture). This affects versions `1.0.0` to `1.8.x` and is fixed in `1.9.0`.

## [1.7.0] - 2026-01-15

### Changed

- Update Bitmovin's native Android SDK version to [`3.138.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31380)
- Update IMA SDK dependency on Android to `3.38.0`
- Update Bitmovin's native iOS SDK version to [`3.105.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31050)
- Update the Google Cast iOS Sender SDK used by the example app to `4.8.4`

## [1.6.0] - 2025-12-11

### Added

- `MetadataParsedEvent` and `MetadataEvent` to signal when metadata is parsed or encountered during playback. See the new **BasicMetadata** sample in our demo app for a working demonstration.
  - These events come with typed metadata models (ID3, HLS Date Range, EMSG, and SCTE)

### Changed

- Update Bitmovin's native Android SDK version to [`3.135.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31350)

## [1.5.0] - 2025-12-05

### Added

- `pictureInPictureActions` property on `<PlayerView>` to configure Picture in Picture actions
  - `PictureInPictureAction.TogglePlayback` to add a play/pause action
  - `PictureInPictureAction.Seek` to add seek forward and seek backward for 10 seconds actions
- Android: `PictureInPictureConfig.shouldEnterOnBackground` now automatically requests Picture in Picture when the app is backgrounded, matching iOS behavior
- `PlayerViewConfig.uiConfig.enableWebViewInspecting` to allow inspection of the Player UI WebView on iOS

### Changed

- Update Bitmovin's native Android SDK version to [`3.134.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31340)
- Update Bitmovin's native iOS SDK version to [`3.102.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#31020)
- When no subtitle is selected on iOS/tvOS, it returns `null` instead of a track with identifier `off` to align with the Android Player SDK behavior
- `SubtitleChangedEvent`'s properties of `oldSubtitleTrack` and `newSubtitleTrack` are now optional to align with the native Player SDKs

### Fixed

- Android: `player.setSubtitleTrack()` now correctly disables subtitles when passing `undefined` as a parameter. Calling `player.setSubtitleTrack()` without a parameter is no longer supported
- Android: Improve lifecycle handling to free resources

## [1.4.0] - 2025-11-06

### Changed

- Update Bitmovin's native Android SDK version to [`3.132.1+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31321)
- Update Bitmovin's native iOS SDK version to [`3.98.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3980)

### Fixed

- iOS: race condition causing invalid initial state for full screen button on `PlayerView`

## [1.3.0] - 2025-10-29

### Added

- `AdvertisingConfig.ima` namespace with type `ImaAdvertisingConfig`
- `ImaAdvertisingConfig.beforeInitialization` API to allow customization of IMA SDK behavior via `ImaSettings`
  - `ImaSettings.ppid` property to allow setting Publisher Provided Identification (PPID) sent with ad requests.
  - `ImaSettings.language` property to set the language for ad UI elements via IETF BCP 47 language tag.
  - `ImaSettings.maxRedirects` property to set the maximum number of redirects the IMA SDK will follow when loading ads.
  - `ImaSettings.enableBackgroundPlayback` property to allow ads to continue playing when the app goes into the background on iOS and tvOS.
  - `ImaSettings.playerVersion` property to set a custom player version string sent with ad requests.
  - `ImaSettings.sessionId` property to set a custom session ID sent with ad requests.
  - `ImaSettings.sameAppKeyEnabled` property to enable Same App Key feature for ad requests on iOS.
- Android: `AudioQuality.channelCount`, providing the channel count associated with `AudioQuality`.

### Changed

- Update Bitmovin's native Android SDK version to [`3.131.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31310)

### Fixed

- Android: `AudioTrack.qualities` API returning empty list when no audio qualities are available

## [1.2.0] - 2025-10-17

### Changed

- Update Bitmovin's native iOS SDK version to [`3.97.2`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3972)
- Update Bitmovin's native Android SDK version to [`3.128.0+jason`](https://developer.bitmovin.com/playback/docs/release-notes-android#31280)
- Update IMA SDK dependency on iOS to `3.26.1`
- Update IMA SDK dependency on tvOS to `4.15.1`
- Update IMA SDK dependency on Android to `3.37.0`

## [1.1.0] - 2025-09-03

### Changed

- Update Bitmovin's native Android SDK version to [`3.123.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#31230)
- Update Bitmovin's native iOS SDK version to [`3.94.1`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3941)

### Fixed

- Crash when using `react-native-reanimated` along with `bitmovin-player-react-native` and playing a live stream
- Expo config plugin feature configurations taking no effect
- Example application crash on tvOS simulator

## [1.0.0] - 2025-08-04

### Breaking Change

- Introduction of Expo SDK support. Upgrading requires following the [Migration Guide](https://developer.bitmovin.com/playback/docs/react-native-migrating-to-v1).

### Added

- React Native New Architecture Support
- Expo Config Plugin to manage native configuration from `app.config.ts`.
- Automatic configuration for Google Cast, Offline, Picture-in-Picture, AirPlay, and Background Playback through Expo plugin.

### Changed

- Minimum iOS/tvOS version is now 15.1+ (was 14.0+). Due to a transient React Native minimum [iOS/tvOS version change](https://github.com/react-native-community/discussions-and-proposals/discussions/812).
- Minimum Android SDK version is now 24 (was 21). Due to a transient React Native minimum [Android version change](https://github.com/react-native-community/discussions-and-proposals/discussions/802).
- Native setup is now automated through Expo SDK - manual configuration is no longer required for v1.0.0+.

## [0.44.0] - 2025-07-25

### Changed

- Update Bitmovin's native Android SDK version to [`3.118.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#31180)
- Update Bitmovin's native iOS SDK version to [`3.93.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3930)
- Android: Add null safety checks to `ReadableMap`/`ReadableArray` calls in `JsonConverter`

### Removed

- Android: `TweaksConfig.shouldApplyTtmlRegionWorkaround` as support for TTML attributes defined in a Region's Style has improved

## [0.43.0] - 2025-06-30

### Added

- Android: `AudioTrack.qualities`, providing the `AudioQuality`s associated with the `AudioTrack`

### Changed

- Update Bitmovin's native Android SDK version to [`3.115.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#31150)
- Update Bitmovin's native iOS SDK version to [`3.92.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3920)

## [0.42.0] - 2025-06-02

### Changed

- Update Bitmovin's native Android SDK version to [`3.112.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#31120)
- Update Bitmovin's native iOS SDK version to [`3.90.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3900)

### Added

- `SubtitleTrack.roles` and `AudioTrack.roles` to list the associated `MediaTrackRole` information

## [0.41.0] - 2025-04-02

### Changed

- Update react-native-screens to v3.35.0 for Android SDK version compatibility

### Added

- Android: `DecoderConfig.decoderPriorityProvider`, a callback interface to specify which decoder implementation the Player should use to decode the media

### Changed

- Update IMA SDK dependency on Android to `3.35.1`

## [0.40.0] - 2025-03-20

### Changed

- Update Bitmovin's native Android SDK version to [`3.104.2`](https://developer.bitmovin.com/playback/docs/release-notes-android#31042)
- Update Bitmovin's native iOS SDK version to [`3.85.2`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3852)

## [0.39.0] - 2025-03-07

### Added

- `CueEnterEvent.image` and `CueExitEvent.image` to expose the Base64 encoded image data URI of the cue when available

## [0.38.0] - 2025-02-28

### Changed

- Update Bitmovin's native Android SDK version to [`3.104.1`](https://developer.bitmovin.com/playback/docs/release-notes-android#31041)
- Update Bitmovin's native iOS SDK version to [`3.85.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3850)

## [0.37.0] - 2025-01-17

### Fixed

- Android: App crashes when `mediaControlConfig.isEnabled` is set to `false` and the player gets destroyed

## [0.36.0] - 2024-12-20

### Changed

- Update Bitmovin's native iOS SDK version to [`3.80.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3800)

### Added

- Android: `PlayerViewConfig.surfaceType` that allows to render video on a `TextureView`

## [0.35.0] - 2024-12-10

### Changed

- Update Bitmovin's native Android SDK version to [`3.98.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3980)
- Update Bitmovin's native iOS SDK version to [`3.79.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3790)

### Fixed

- Android: Controls disappearing post midroll ads on select device by setting background color to `Color.TRANSPARENT` on IMA Ad container

## [0.34.0] - 2024-12-04

### Changed

- Update Bitmovin's native Android SDK version to [`3.96.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3960)

## [0.33.0] - 2024-11-28

### Added

- Android: `TweaksConfig.forceReuseVideoCodecReasons` that allows to force the reuse of the video codec despite a configuration change. This flag should be set only, if it is known that the codec can handle the given configuration change.
- `DebugConfig.isDebugLoggingEnabled` and `DebugConfig.setDebugLoggingEnabled(value: boolean)` to check and set whether debug logging is enabled. Debug logging helps diagnose problems and trace the flow of execution within the Player and **should not be enabled in production** as it may log sensitive or confidential information to the console.

### Changed

- Update Bitmovin's native iOS SDK version to [`3.78.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3780)
- Update Bitmovin's native Android SDK version to [`3.94.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3940)

## [0.32.0] - 2024-11-14

### Changed

- Update Bitmovin's native Android SDK version to [`3.92.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3920)

### Fixed

- Error where setting `PlaybackConfig.isAutoplayEnabled = true` causes the player view creation to fail on Android
- Potential infinite stall when using `NetworkConfig.preprocessHttpRequest` and `NetworkConfig.preprocessHttpResponse` on Android

## [0.31.0] - 2024-11-07

### Added

- `MediaControlConfig` to configure the media control information for the application. When `isEnabled` is `true`, the current media information will be shown on the lock-screen, in notifications, and within the control center
- Android: `playerConfig.playbackConfig.isBackgroundPlaybackEnabled` to support background playback

### Changed

- Update Bitmovin's native Android SDK version to [`3.91.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3910)

### Deprecated

- `TweaksConfig.updatesNowPlayingInfoCenter` in favor of `MediaControlConfig.isEnabled`

## [0.30.0] - 2024-10-31

### Changed

- Update Bitmovin's native Android SDK version to [`3.90.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3900)
- Update Bitmovin's native iOS SDK version to [`3.77.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3770)

### Added

- `WebUiConfig.variant` to set the UI variant that should be used by the Bitmovin Web UI

### Fixed

- Spatial navigation in the Web UI does not work properly

## [0.29.0] - 2024-09-09

### Added

- Android: `AdaptationConfig.initialBandwidthEstimateOverride` to override the selection of the optimal media tracks before actual bandwidth data is available

### Changed

- Update Bitmovin's native Android SDK version to [`3.82.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3820)
- Update Bitmovin's native iOS SDK version to [`3.71.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3710)
- Update IMA SDK dependency on Android to `3.33.0`

### Changed

## [0.28.0] - 2024-08-07

### Added

- Android: `AdItem.preloadOffset` to control when ad manifest gets loaded

### Changed

- Update Bitmovin's native Android SDK version to [`3.78.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3780)
- Update Bitmovin's native iOS SDK version to [`3.67.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3670)

## [0.27.1] - 2024-07-05

### Fixed

- `player.setMaxSelectableBitrate(null)` does not reset the maximum selectable bitrate on iOS and tvOS
- Building with Xcode 16 beta due to negative integer overflow error with `UInt` type

## [0.27.0] - 2024-06-21

### Changed

- Update Google IMA SDK dependencies to `3.23.0` for iOS, and to `4.13.0` for tvOS
- Update example app dependency: Google Cast iOS sender SDK to `4.8.1`
- Update Bitmovin's native Android SDK version to [`3.74.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3740)
- Update Bitmovin's native iOS SDK version to [`3.66.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3660)

## [0.26.0] - 2024-06-14

### Added

- Support for `Player.setVideoQuality()` API to enable video quality selection on Android

### Changed

- Update Bitmovin's native Android SDK version to [`3.73.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3730)
- Update Bitmovin's native iOS SDK version to [`3.65.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3650)

### Fixed

- Missing parameter documentations in the API reference

## [0.25.0] - 2024-06-07

### Added

- `viewRef` property to `PlayerView` to allow setting a reference to the native view

### Fixed

- iOS: Possible crash on hot-reload

## [0.24.0] - 2024-06-04

### Added

- `NetworkConfig` to configure the network request manipulation functionality
  - `preprocessHttpRequest(type, request) => Promise<HttpRequest>` to pre-process an HTTP request before the request is executed by the player
  - `preprocessHttpResponse(type, response) => Promise<HttpResponse>` to pre-process an HTTP response before it gets passed to the player

### Changed

- Update Bitmovin's native Android SDK version to [`3.72.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3720)
- Update Bitmovin's native iOS SDK version to [`3.64.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3640)

### Fixed

- Android: Can't create a new Player with an existing NativeID (to bind to the same native Player)
- iOS: Performance problem with large WebVTT thumbnail or subtitle tracks

## [0.23.0] - 2024-05-08

### Changed

- Update Bitmovin's native Android SDK version to [`3.68.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3680)
- Update Bitmovin's native iOS SDK version to [`3.62.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3620)

### Fixed

- Android: Player Web UI freezing sometimes, under excessive WebUI-RN code messaging

## [0.22.0] - 2024-04-15

### Added

- iOS: `TweaksConfig.updatesNowPlayingInfoCenter` to decide whether AVKit should update Now Playing information automatically when using System UI. You may want to disable automatic updates in case they are interfering with manual updates you are performing

### Changed

- Update Bitmovin's native iOS SDK version to [`3.60.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3600)
- Update IMA SDK dependency on iOS to `3.19.1`, respectively `4.9.2` for tvOS

## [0.21.0] - 2024-04-08

### Fixed

- Android: Entering Picture-in-Picture automatically when navigating the app to the background after activating Picture-in-Picture mode once
- Android: Example app Toolbar not visible after going into PiP mode -> Dismissing PiP window (stopping the app) -> Opening the app again

### Changed

- Android: Default Picture-in-Picture implementation doesn't automatically hide/show the Toolbar anymore. This should be handled by the app itself, check out the sample app for an example implementation
- Update Bitmovin's native Android SDK version to [`3.65.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3650)
- Update Bitmovin's native iOS SDK version to [`3.59.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3590)

## [0.20.0] - 2024-03-29

### Added

- `preferSoftwareDecodingForAds` in `TweaksConfig` to use software decoding for ads, which can be useful for low-end Android devices
- `hideFirstFrame` in `PlayerViewConfig` to ensure no frame of the main content is shown before pre-roll ads

### Changed

- Update Bitmovin's native Android SDK version to [`3.64.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3640)

## [0.19.0] - 2024-03-22

### Added

- `CueEnterEvent` and `CueExitEvent` to signal when a subtitle entry transitions into an active or inactive status respectively

### Changed

- Update Bitmovin's native Android SDK version to [`3.63.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3630)
- Update Bitmovin's native iOS SDK version to [`3.57.2`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3572)

### Fixed

- Fix potential event name conflicts with other 3rd party libraries

## [0.18.0] - 2024-03-06

### Changed

- React Native version to `0.73.4`
- Update Bitmovin's native Android SDK version to [`3.61.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3610)
- Update Bitmovin's native iOS SDK version to [`3.56.3`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3563)

### Fixed

- Android: Subtitles appear out of frame

## [0.17.0] - 2024-01-26

### Added

- Support for side-loaded SRT (SubRip) subtitles

### Changed

- Update Bitmovin's native iOS SDK version to [`3.55.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3550)

### Fixed

- Remove `patch-package` usage from released product

## [0.16.0] - 2024-01-17

### Changed

- Update Bitmovin's native Android SDK version to [`3.56.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3560)
- Android: Kotlin version to `1.9.21`

## [0.15.0] - 2023-12-18

### Added

- Player (E2E) tests for Android and iOS can now be executed via `yarn integration-test test:android` and `yarn integration-test test:ios` respectively

### Changed

- React Native version to `0.72.6`
- React Native peer dependency version to `0.65.0+`
- Update Bitmovin's native Android SDK version to [`3.54.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3540)
- Android: Kotlin version to `1.8.20`

## [0.14.2] - 2023-11-27

### Fixed

- Android: `onEvent` callback not being called on `PlayerView`
- iOS: `onEvent` on iOS has incomplete payload information
- tvOS: Picture in Picture sample screen has unwanted padding
- iOS: hide home indicator when entering fullscreen mode in the example application
- iOS: invalid `loadingState` value in `SeekEvent`, `SourceLoadEvent`, `SourceLoadedEvent` and in `SourceUnloadedEvent`

## [0.14.1] - 2023-11-16

### Fixed

- Android: `PlayerView` destroys attached `Player` instance on destroy. `Player` lifecycle must be handled on the creation side

## [0.14.0] - 2023-11-14

### Added

- `LiveConfig.minTimeshiftBufferDepth` to control the minimum buffer depth of a stream needed to enable time shifting
- `Player.buffer` to control buffer preferences and to query the current buffer state
- `DownloadFinishedEvent` to signal when the download of specific content has finished
- `Player.videoQuality`, `Player.availableVideoQualities`, and `VideoDownloadQualityChangedEvent` to query current video qualities and listen to related changes
- `Player.playbackSpeed`, `Player.canPlayAtPlaybackSpeed`, `PlaybackSpeedChangedEvent` to query, control, and listen to changes to the speed of the playback
- Support for `UserInterfaceType.Subtitle` on Android

### Fixed

- Android: Playback doesn't pause when app goes to background
- Android: `PlayerView.onDestroy` not being called when the view is detached from the view hierarchy

## [0.13.0] - 2023-10-20

### Added

- API Reference now can be found [here](https://cdn.bitmovin.com/player/reactnative/0/docs/index.html)
- `PlayerViewConfig` with a `UiConfig` to the `PlayerView` to enable configuration of the visual presentation and behaviour
- `PictureInPictureConfig` to `PlayerViewConfig` to allow configuring the Picture in Picture behavior
- `PictureInPictureConfig.isEnabled` to enable configuring if Picture in Picture is enabled
- `PictureInPictureConfig.shouldEnterOnBackground` to start Picture in Picture automatically when the app transitions to background
- `onPictureInPictureAvailabilityChanged` event is now emitted on iOS and tvOS in addition to Android
- `BufferConfig` to configure player buffer depth
- `PlayerView.isPictureInPictureRequested` to programmatically create a Picture in Picture request
- `PlayerView.scalingMode` to allow changing the video scaling mode

### Changed

- Update IMA SDK dependency on Android to `3.31.0`
- Update Bitmovin's native Android SDK version to [`3.47.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3470)

### Deprecated

- `PlaybackConfig.isPictureInPictureEnabled` in favor of `PictureInPictureConfig.isEnabled`

## [0.12.0] - 2023-09-25

### Added

- `DefaultMetadata` for configuration of the bundled analytics collector
- `Player.analytics` to access the `AnalyticsApi` and interact with the bundled analytics collector
- `SourceConfig.analyticsSourceMetadata` for extended configuration of the bundled analytics collector
- Google Cast SDK support for Android and iOS

### Changed

- `AnalyticsConfig` properties to match the Bitmovin analytics v3 API
- Use `jason` build of Bitmovin's native Android SDK
- Update Bitmovin's native Android SDK version to [`3.44.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3440)

### Removed

- `AnalyticsCollector` in favor of the bundled analytics functionality
- `CdnProvider`, as the property on the `AnalyticsConfig` is now a `string`

## [0.11.0] - 2023-09-11

### Added

- `Player.getAudioTrack` and `Player.getSubtitleTrack` APIs to get currently selected audio and subtitle tracks
- `SourceConfig.description` property to allow setting a description for the source
- `Player.getThumbnail` and `Source.getThumbnail` APIs to get thumbnail images

### Changed

- Update Bitmovin's native Android SDK version to [`3.43.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3430)

## [0.10.0] - 2023-09-04

### Added

- Offline playback support on Android and iOS
- `SourceConfig.options` to enable configuring stream start position
- `PlayerConfig.adaptationConfig` to allow configuring the player's adaptation behavior
- `Player.setMaxSelectableBitrate` to allow setting the maximum selectable bitrate on the `Player`

## [0.9.2] - 2023-08-24

### Changed

- Update Bitmovin's native iOS SDK version to [`3.43.1`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3431)

## [0.9.1] - 2023-08-17

### Fixed

- Android: Player sometimes plays sound but doesn't display video nor controls.

## [0.9.0] - 2023-08-11

### Added

- Support for `Player.analyticsCollector.addSourceMetadata` to allow updating metadata assigned to the current source
- Support for `CustomData.experimentName` for the A/B testing support with Bitmovin Analytics
- iOS, tvOS: Support for configuring UI type via `StyleConfig.userInterfaceType`

### Changed

- Update Bitmovin's native iOS SDK version to [`3.42.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3420)

### Fixed

- Android: Player sometimes plays sound but no video

## [0.8.0] - 2023-07-31

### Added

- Support for programmatic fullscreen request (`PlayerView.isFullscreenRequested`)

### Changed

- Update Bitmovin's native iOS SDK version to [`3.41.2`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3412)
- Update Bitmovin's native Android SDK version to [`3.40.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3400)
- Update IMA SDK dependency on iOS to `3.18.4`, respectively `4.8.2` for tvOS
- Update IMA SDK dependency on Android to `3.29.0`

### Fixed

- Android: Sporadic black screen after initialization

## [0.7.2] - 2023-07-03

### Fixed

- Android: None of the Player Web UI menu items work (anything that triggers a native UI pop up)

## [0.7.1] - 2023-06-29

### Added

- Support for `Player.timeShift` and `timeShift` related events

### Fixed

- Project forces the usage of specific `react-native` version

## [0.7.0] - 2023-06-26

### Added

- Support for `SourceConfig.metadata` and `Source.metadata` to allow passing custom metadata to the Player UI
- Support for `CustomMessageHandler` to allow two-way communication between the Player UI and the React Native app

### Fixed

- Android module build issues

## [0.6.0] - 2023-03-27

### Added

- Support for programmatic audio and subtitle track selection. (Thanks to @joornby-angel)
- Custom header support for DRM playback on Android.
- Support for keeping the DRM session alive for consecutive DRM protected sources on Android.

### Changed

- Update Bitmovin's native iOS SDK version to [`v3.36.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3360).
- Update Bitmovin's native Android SDK version to [`v3.35.0`](https://developer.bitmovin.com/playback/docs/release-notes-android#3350).

## [0.5.1] - 2023-01-23

### Fixed

- Fix missing export of `FullscreenHandler` to allow fullscreen support to be integrated.

## [0.5.0] - 2023-01-13

This version introduces analytics integration, fullscreen support and customizing the Player UI.

### Added

- Built-in Bitmovin Analytics integration.
- `FullscreenHandler` support.
- Bitmovin Player Web UI customization via `styleConfig` property on player creation.

## [0.4.0] - 2022-11-24

This version introduces the advertising API, full Picture in Picture support and exposes Stall events.

### Added

- Advertising API support.
- Complete Picture in Picture support.
- `onStallStarted`/`onStallEnded` events support. (Thanks to @joornby-angel)

## [0.3.1] - 2022-10-26

Adds tweaks configuration support.

### Added

- Support for setting `TweaksConfig` on both Android and iOS.

## [0.3.0] - 2022-10-13

Adds support for tvOS projects and ability to customize the default playback behavior of `Player` objects.

### Added

- Custom playback configuration option as `PlayerConfig.playbackConfig`. (Thanks to @jonathanm-tkf)

### Changed

- Update Bitmovin's native iOS SDK version to [`v3.28.0`](https://developer.bitmovin.com/playback/docs/release-notes-ios#3280).
- Update Bitmovin's native Android SDK version to [`v3.24.2`](https://developer.bitmovin.com/playback/docs/release-notes-android#3242).
- Setup a new tvOS target on example app's `.xcodeproj` file.
- Replace `react-native` with `react-native-tvos` on the example app.

### Fixed

- Fix pod installation error on tvOS projects by adding `:tvos => 12.4` to the list of supported platforms.

## [0.2.1] - 2022-09-19

Fixes an NPM installation issue.

### Fixed

- Fix installation error caused by wrong husky setup when fetching package from NPM.

## [0.2.0] - 2022-08-23

Adds support for DRM playback on Android (Widevine only) and iOS (FairPlay only), as well as configuring
external subtitle tracks for a stream source.

### Added

- Basic DRM playback support.
- External subtitle tracks option on the source configuration.
- Support for listening subtitle track events via `PlayerView`'s component props.
- `Player.getAvailableSubtitles()` method for fetching the available subtitle tracks in the player's active source.

### Changed

- Setup a list of examples in the example app using [React Navigation](https://github.com/react-navigation/react-navigation).

### Fixed

- Fix error caused when navigating back from screens containing a `PlayerView` child.

## [0.1.0] - 2022-07-11

Adds support for basic playback using Bitmovin's Web UI as the default (and only) player UI.
No support for custom UI yet.

### Added

- Native react component bridge to SDKs `PlayerView`.
- Minimal set of Player APIs through `Player` and `usePlayer` constructs.
- Support for listening most of `Player` and `Source` events via `PlayerView`'s component props.
- Simple React Native app to exemplify and test library features in development.

[0.4.0]: https://github.com/bitmovin/bitmovin-player-react-native/releases/tag/v0.4.0
[0.3.1]: https://github.com/bitmovin/bitmovin-player-react-native/releases/tag/v0.3.1
[0.3.0]: https://github.com/bitmovin/bitmovin-player-react-native/releases/tag/v0.3.0
[0.2.1]: https://github.com/bitmovin/bitmovin-player-react-native/releases/tag/v0.2.1
[0.2.0]: https://github.com/bitmovin/bitmovin-player-react-native/releases/tag/v0.2.0
[0.1.0]: https://github.com/bitmovin/bitmovin-player-react-native/releases/tag/v0.1.0

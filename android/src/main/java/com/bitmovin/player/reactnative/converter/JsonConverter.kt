package com.bitmovin.player.reactnative.converter

import android.text.Layout.Alignment
import android.util.Base64
import android.util.Log
import com.bitmovin.analytics.api.AnalyticsConfig
import com.bitmovin.analytics.api.CustomData
import com.bitmovin.analytics.api.DefaultMetadata
import com.bitmovin.analytics.api.RetryPolicy
import com.bitmovin.analytics.api.SourceMetadata
import com.bitmovin.player.api.BandwidthMeterType
import com.bitmovin.player.api.DeviceDescription.DeviceName
import com.bitmovin.player.api.ExperimentalBitmovinApi
import com.bitmovin.player.api.ForceReuseVideoCodecReason
import com.bitmovin.player.api.PlaybackConfig
import com.bitmovin.player.api.PlayerConfig
import com.bitmovin.player.api.TweaksConfig
import com.bitmovin.player.api.advertising.Ad
import com.bitmovin.player.api.advertising.AdBreak
import com.bitmovin.player.api.advertising.AdConfig
import com.bitmovin.player.api.advertising.AdData
import com.bitmovin.player.api.advertising.AdItem
import com.bitmovin.player.api.advertising.AdQuartile
import com.bitmovin.player.api.advertising.AdSource
import com.bitmovin.player.api.advertising.AdSourceType
import com.bitmovin.player.api.advertising.AdvertisingConfig
import com.bitmovin.player.api.advertising.ShouldLoadAdItemCallback
import com.bitmovin.player.api.advertising.ShouldPlayAdBreakCallback
import com.bitmovin.player.api.buffer.BufferConfig
import com.bitmovin.player.api.buffer.BufferLevel
import com.bitmovin.player.api.buffer.BufferMediaTypeConfig
import com.bitmovin.player.api.buffer.BufferType
import com.bitmovin.player.api.casting.RemoteControlConfig
import com.bitmovin.player.api.decoder.DecoderConfig
import com.bitmovin.player.api.decoder.DecoderPriorityProvider
import com.bitmovin.player.api.decoder.DecoderPriorityProvider.DecoderContext
import com.bitmovin.player.api.decoder.MediaCodecInfo
import com.bitmovin.player.api.deficiency.DeficiencyData
import com.bitmovin.player.api.drm.PrepareLicenseCallback
import com.bitmovin.player.api.drm.PrepareMessageCallback
import com.bitmovin.player.api.drm.WidevineConfig
import com.bitmovin.player.api.event.Event
import com.bitmovin.player.api.event.PlayerEvent
import com.bitmovin.player.api.event.SourceEvent
import com.bitmovin.player.api.event.data.CastPayload
import com.bitmovin.player.api.event.data.SeekPosition
import com.bitmovin.player.api.live.LiveConfig
import com.bitmovin.player.api.media.AdaptationConfig
import com.bitmovin.player.api.media.MediaTrackRole
import com.bitmovin.player.api.media.MediaType
import com.bitmovin.player.api.media.audio.AudioTrack
import com.bitmovin.player.api.media.audio.quality.AudioQuality
import com.bitmovin.player.api.media.subtitle.Cue
import com.bitmovin.player.api.media.subtitle.SubtitleTrack
import com.bitmovin.player.api.media.thumbnail.Thumbnail
import com.bitmovin.player.api.media.thumbnail.ThumbnailTrack
import com.bitmovin.player.api.media.video.quality.DynamicRange
import com.bitmovin.player.api.media.video.quality.VideoQuality
import com.bitmovin.player.api.metadata.Metadata
import com.bitmovin.player.api.metadata.daterange.DateRangeMetadata
import com.bitmovin.player.api.metadata.emsg.EventMessage
import com.bitmovin.player.api.metadata.id3.ApicFrame
import com.bitmovin.player.api.metadata.id3.BinaryFrame
import com.bitmovin.player.api.metadata.id3.ChapterFrame
import com.bitmovin.player.api.metadata.id3.ChapterTocFrame
import com.bitmovin.player.api.metadata.id3.CommentFrame
import com.bitmovin.player.api.metadata.id3.GeobFrame
import com.bitmovin.player.api.metadata.id3.Id3Frame
import com.bitmovin.player.api.metadata.id3.PrivFrame
import com.bitmovin.player.api.metadata.id3.TextInformationFrame
import com.bitmovin.player.api.metadata.id3.UrlLinkFrame
import com.bitmovin.player.api.metadata.scte.ScteMessage
import com.bitmovin.player.api.network.HttpRequest
import com.bitmovin.player.api.network.HttpRequestType
import com.bitmovin.player.api.network.HttpResponse
import com.bitmovin.player.api.network.NetworkConfig
import com.bitmovin.player.api.network.PreprocessHttpRequestCallback
import com.bitmovin.player.api.network.PreprocessHttpResponseCallback
import com.bitmovin.player.api.offline.options.OfflineContentOptions
import com.bitmovin.player.api.offline.options.OfflineOptionEntry
import com.bitmovin.player.api.playlist.PlaylistOptions
import com.bitmovin.player.api.playlist.ReplayMode
import com.bitmovin.player.api.source.LoadingState
import com.bitmovin.player.api.source.Source
import com.bitmovin.player.api.source.SourceConfig
import com.bitmovin.player.api.source.SourceOptions
import com.bitmovin.player.api.source.SourceType
import com.bitmovin.player.api.source.TimelineReferencePoint
import com.bitmovin.player.api.ui.PlayerViewConfig
import com.bitmovin.player.api.ui.ScalingMode
import com.bitmovin.player.api.ui.StyleConfig
import com.bitmovin.player.api.ui.SurfaceType
import com.bitmovin.player.api.ui.UiConfig
import com.bitmovin.player.reactnative.PictureInPictureAction
import com.bitmovin.player.reactnative.PictureInPictureConfig
import com.bitmovin.player.reactnative.RNBufferLevels
import com.bitmovin.player.reactnative.RNPlayerViewConfigWrapper
import com.bitmovin.player.reactnative.RNStyleConfigWrapper
import com.bitmovin.player.reactnative.UserInterfaceType
import com.bitmovin.player.reactnative.callBlocking
import com.bitmovin.player.reactnative.callSuspending
import com.bitmovin.player.reactnative.extensions.get
import com.bitmovin.player.reactnative.extensions.getArray
import com.bitmovin.player.reactnative.extensions.getBooleanOrNull
import com.bitmovin.player.reactnative.extensions.getDoubleOrNull
import com.bitmovin.player.reactnative.extensions.getInt
import com.bitmovin.player.reactnative.extensions.getMap
import com.bitmovin.player.reactnative.extensions.getName
import com.bitmovin.player.reactnative.extensions.getString
import com.bitmovin.player.reactnative.extensions.set
import com.bitmovin.player.reactnative.extensions.toBase64DataUri
import com.bitmovin.player.reactnative.extensions.toMap
import com.bitmovin.player.reactnative.extensions.toMapList
import com.bitmovin.player.reactnative.extensions.withArray
import com.bitmovin.player.reactnative.extensions.withBoolean
import com.bitmovin.player.reactnative.extensions.withCallback
import com.bitmovin.player.reactnative.extensions.withDouble
import com.bitmovin.player.reactnative.extensions.withInt
import com.bitmovin.player.reactnative.extensions.withMap
import com.bitmovin.player.reactnative.extensions.withString
import com.bitmovin.player.reactnative.extensions.withStringArray
import com.bitmovin.player.reactnative.toNativeValue
import expo.modules.kotlin.AppContext
import expo.modules.kotlin.jni.JavaScriptWeakObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.future.future
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

/**
 * Filters out null values from a map to ensure compatibility with Expo modules
 */
private fun Map<String, Any?>.filterNotNullValues(): Map<String, Any> =
    this.filterValues { it != null }.mapValues { it.value!! }

private inline fun MutableMap<String, Any>.putIfNotNull(key: String, value: Any?) {
    value?.let { put(key, it) }
}

fun Map<String, Any?>?.toDecoderConfig(appContext: AppContext): DecoderConfig? {
    if (this == null) return null
    val callback = getMap("decoderPriorityProvider")?.get("overrideDecodersPriority") as? JavaScriptWeakObject
    return DecoderConfig(
        decoderPriorityProvider = object : DecoderPriorityProvider {
            override fun overrideDecodersPriority(
                context: DecoderPriorityProvider.DecoderContext,
                preferredDecoders: List<MediaCodecInfo>,
            ): List<MediaCodecInfo> {
                return callback?.callBlocking(
                    appContext,
                    context.toJson(),
                    preferredDecoders.map { it.toJson() },
                ) {
                    @Suppress("UNCHECKED_CAST")
                    (it.toNativeValue() as? List<Map<String, Any?>>)?.toMediaCodecInfoList()
                } ?: preferredDecoders
            }
        },
    )
}

fun Map<String, Any?>.toPlayerConfig(
    appContext: AppContext,
    networkScope: CoroutineScope?,
): PlayerConfig = PlayerConfig(
    key = getString("licenseKey"),
).apply {
    withMap("playbackConfig") { playbackConfig = it.toPlaybackConfig(appContext) }
    withMap("styleConfig") { styleConfig = it.toStyleConfig() }
    withMap("tweaksConfig") { tweaksConfig = it.toTweaksConfig() }
    withMap("advertisingConfig") { advertisingConfig = it.toAdvertisingConfig(appContext) }
    withMap("adaptationConfig") { adaptationConfig = it.toAdaptationConfig() }
    withMap("remoteControlConfig") { remoteControlConfig = it.toRemoteControlConfig() }
    withMap("bufferConfig") { bufferConfig = it.toBufferConfig() }
    withMap("liveConfig") { liveConfig = it.toLiveConfig() }
    networkScope?.let { scope -> withMap("networkConfig") { networkConfig = it.toNetworkConfig(appContext, scope) } }
}

fun Map<String, Any?>.toBufferMediaTypeConfig(): BufferMediaTypeConfig = BufferMediaTypeConfig().apply {
    withDouble("forwardDuration") { forwardDuration = it }
}

fun Map<String, Any?>.toBufferConfig(): BufferConfig = BufferConfig().apply {
    withMap("audioAndVideo") { audioAndVideo = it.toBufferMediaTypeConfig() }
    withDouble("restartThreshold") { restartThreshold = it }
    withDouble("startupThreshold") { startupThreshold = it }
}

private fun Map<String, Any?>.toRemoteControlConfig(): RemoteControlConfig = RemoteControlConfig().apply {
    withString("receiverStylesheetUrl") { receiverStylesheetUrl = it }
    withMap("customReceiverConfig") { customReceiverConfig = it.mapValues { entry -> entry.value as? String } }
    withBoolean("isCastEnabled") { isCastEnabled = it }
    withBoolean("sendManifestRequestsWithCredentials") { sendManifestRequestsWithCredentials = it }
    withBoolean("sendSegmentRequestsWithCredentials") { sendSegmentRequestsWithCredentials = it }
    withBoolean("sendDrmLicenseRequestsWithCredentials") { sendDrmLicenseRequestsWithCredentials = it }
}

fun Map<String, Any?>.toSourceOptions(): SourceOptions = SourceOptions(
    startOffset = getDoubleOrNull("startOffset"),
    startOffsetTimelineReference = getString("startOffsetTimelineReference")?.toTimelineReferencePoint(),
)

fun Map<String, Any?>.toPlaylistOptions(): PlaylistOptions {
    val defaults = PlaylistOptions()
    return PlaylistOptions(
        preloadAllSources = getBooleanOrNull("preloadAllSources") ?: defaults.preloadAllSources,
        replayMode = getString("replayMode")?.toReplayModeOrThrow() ?: defaults.replayMode,
    )
}

private fun String.toReplayModeOrThrow(): ReplayMode = when (this) {
    "playlist" -> ReplayMode.Playlist
    "lastSource" -> ReplayMode.LastSource
    else -> throw IllegalArgumentException("Unknown replay mode: $this")
}

private fun String.toTimelineReferencePoint(): TimelineReferencePoint? = when (this) {
    "start" -> TimelineReferencePoint.Start
    "end" -> TimelineReferencePoint.End
    else -> null
}

private fun Map<String, Any?>.toAdaptationConfig(): AdaptationConfig = AdaptationConfig().apply {
    withInt("maxSelectableBitrate") { maxSelectableVideoBitrate = it }
    withInt("initialBandwidthEstimateOverride") { initialBandwidthEstimateOverride = it.toLong(); }
}

fun Map<String, Any?>.toPlaybackConfig(appContext: AppContext): PlaybackConfig = PlaybackConfig(
    // The SDK exposes decoderConfig as a val; it must be supplied to the constructor.
    decoderConfig = withMap("decoderConfig") { it.toDecoderConfig(appContext) } ?: DecoderConfig(),
).apply {
    withBoolean("isAutoplayEnabled") { isAutoplayEnabled = it }
    withBoolean("isMuted") { isMuted = it }
    withBoolean("isTimeShiftEnabled") { isTimeShiftEnabled = it }
    withBoolean("handleAudioFocus") { handleAudioFocus = it }
    withBoolean("isTunneledPlaybackEnabled") { isTunneledPlaybackEnabled = it }
}

fun Map<String, Any?>.toStyleConfig(): StyleConfig = StyleConfig().apply {
    withBoolean("isUiEnabled") { isUiEnabled = it }
    getString("playerUiCss")?.takeIf { it.isNotEmpty() }?.let { playerUiCss = it }
    getString("supplementalPlayerUiCss")?.takeIf { it.isNotEmpty() }?.let { supplementalPlayerUiCss = it }
    getString("playerUiJs")?.takeIf { it.isNotEmpty() }?.let { playerUiJs = it }
    withString("scalingMode") { scalingMode = ScalingMode.valueOf(it) }
}

private fun String.toForceReuseVideoCodecReason(): ForceReuseVideoCodecReason? = when (this) {
    "ColorInfoMismatch" -> ForceReuseVideoCodecReason.ColorInfoMismatch
    "MaxInputSizeExceeded" -> ForceReuseVideoCodecReason.MaxInputSizeExceeded
    "MaxResolutionExceeded" -> ForceReuseVideoCodecReason.MaxResolutionExceeded
    else -> null
}

fun Map<String, Any?>.toTweaksConfig(): TweaksConfig =
    TweaksConfig.Builder().apply {
        withBoolean("enableDrmLicenseRenewRetry") { setEnableDrmLicenseRenewRetry(it) }
        withDouble("timeChangedInterval") { setTimeChangedInterval(it) }
        withInt("bandwidthEstimateWeightLimit") {
            setBandwidthMeterType(
                BandwidthMeterType.Default(
                    bandwidthEstimateWeightLimit = it,
                ),
            )
        }
        withMap("devicesThatRequireSurfaceWorkaround") { devices ->
            val deviceNames = devices.withStringArray("deviceNames") {
                it.filterNotNull().map(::DeviceName)
            } ?: emptyList()
            val modelNames = devices.withStringArray("modelNames") {
                it.filterNotNull().map(::DeviceName)
            } ?: emptyList()
            setDevicesThatRequireSurfaceWorkaround(deviceNames + modelNames)
        }
        withBoolean("languagePropertyNormalization") { setLanguagePropertyNormalization(it) }
        withDouble("localDynamicDashWindowUpdateInterval") { setLocalDynamicDashWindowUpdateInterval(it) }
        withDouble("minForwardBufferLevelForQualityIncrease") { setMinForwardBufferLevelForQualityIncrease(it) }
        withBoolean("useDrmSessionForClearPeriods") { setUseDrmSessionForClearPeriods(it) }
        withBoolean("useDrmSessionForClearSources") { setUseDrmSessionForClearSources(it) }
        withBoolean("useFiletypeExtractorFallbackForHls") { setUseFiletypeExtractorFallbackForHls(it) }
        withStringArray("forceReuseVideoCodecReasons") {
            setForceReuseVideoCodecReasons(
                it
                    .filterNotNull()
                    .mapNotNull(String::toForceReuseVideoCodecReason)
                    .toSet(),
            )
        }
    }.build()

fun Map<String, Any?>.toAdvertisingConfig(appContext: AppContext): AdvertisingConfig {
    val config = AdvertisingConfig(
        withArray("schedule") { it.toMapList().mapNotNull { item -> item?.toAdItem() } } ?: emptyList(),
    )
    // These SDK properties are vals. Copy only the configured callbacks, preserving SDK defaults.
    val configured = config.copy(
        shouldLoadAdItem = withCallback("shouldLoadAdItem") { callback ->
            ShouldLoadAdItemCallback {
                callback.callBlocking(appContext, it.toJson()) { value ->
                    if (value.isBool()) value.getBool() else null
                } ?: true
            }
        } ?: config.shouldLoadAdItem,
        shouldPlayAdBreak = withCallback("shouldPlayAdBreak") { callback ->
            ShouldPlayAdBreakCallback {
                callback.callBlocking(appContext, it.toJson()) { value ->
                    if (value.isBool()) value.getBool() else null
                } ?: true
            }
        } ?: config.shouldPlayAdBreak,
    )
    return configureIma(configured, appContext)
}

fun Map<String, Any?>.toAdItem(): AdItem? {
    return AdItem(
        sources = getArray("sources")?.toMapList()?.mapNotNull { it?.toAdSource() }?.toTypedArray() ?: return null,
        position = getString("position") ?: "pre",
        preloadOffset = getDoubleOrNull("preloadOffset") ?: 0.0,
    )
}

fun Map<String, Any?>.toAdSource(): AdSource? {
    return AdSource(
        type = getString("type")?.toAdSourceType() ?: return null,
        tag = getString("tag") ?: return null,
    )
}

private fun String.toAdSourceType(): AdSourceType? = when (this) {
    "bitmovin" -> AdSourceType.Bitmovin
    "ima" -> AdSourceType.Ima
    "progressive" -> AdSourceType.Progressive
    "unknown" -> AdSourceType.Unknown
    else -> null
}

fun Map<String, Any?>.toSourceConfig(): SourceConfig? {
    val url = getString("url") ?: return null
    val type = getString("type")?.toSourceType() ?: return null
    return SourceConfig(url, type).apply {
        withString("title") { title = it }
        withString("description") { description = it }
        withString("poster") { posterSource = it }
        withBoolean("isPosterPersistent") { isPosterPersistent = it }
        withArray("subtitleTracks") { subtitleTracks ->
            subtitleTracks.indices.forEach { subtitleTrack ->
                subtitleTracks.getMap(subtitleTrack)?.toSubtitleTrack()?.let {
                    addSubtitleTrack(it)
                }
            }
        }
        withString("thumbnailTrack") { thumbnailTrack = it.toThumbnailTrack() }
        withMap("metadata") { metadata = it.toMap() }
        withMap("options") { options = it.toSourceOptions() }
        // Note: cmcdConfig is not yet supported on Android.
    }
}

fun String.toSourceType(): SourceType? = when (this) {
    "dash" -> SourceType.Dash
    "hls" -> SourceType.Hls
    "smooth" -> SourceType.Smooth
    "progressive" -> SourceType.Progressive
    else -> null
}

fun LoadingState.toJson(): Int = when (this) {
    LoadingState.Unloaded -> 0
    LoadingState.Loading -> 1
    LoadingState.Loaded -> 2
}

fun Source.toJson(): Map<String, Any> = mapOf(
    "duration" to duration,
    "isActive" to isActive,
    "isAttachedToPlayer" to isAttachedToPlayer,
    "loadingState" to loadingState.toJson(),
    "metadata" to (config.metadata ?: emptyMap<String, Any>()),
).filterNotNullValues()

fun SeekPosition.toJson(): Map<String, Any> = mapOf(
    "time" to time,
    "source" to source.toJson(),
).filterNotNullValues()

fun SourceEvent.toJson(): Map<String, Any> {
    val baseMap = mutableMapOf<String, Any?>(
        "name" to getName(),
        "timestamp" to timestamp.toDouble(),
    )

    when (this) {
        is SourceEvent.Load -> {
            baseMap["source"] = source.toJson()
        }

        is SourceEvent.Loaded -> {
            baseMap["source"] = source.toJson()
        }

        is SourceEvent.Error -> {
            baseMap["code"] = code.value
            baseMap["message"] = message
            deficiencyData?.toJson()?.let { baseMap["data"] = it }
        }

        is SourceEvent.Warning -> {
            baseMap["code"] = code.value
            baseMap["message"] = message
            deficiencyData?.toJson()?.let { baseMap["data"] = it }
        }

        is SourceEvent.AudioTrackAdded -> {
            baseMap["audioTrack"] = audioTrack.toJson()
        }

        is SourceEvent.AudioTrackChanged -> {
            baseMap["oldAudioTrack"] = oldAudioTrack?.toJson()
            baseMap["newAudioTrack"] = newAudioTrack?.toJson()
        }

        is SourceEvent.AudioTrackRemoved -> {
            baseMap["audioTrack"] = audioTrack.toJson()
        }

        is SourceEvent.SubtitleTrackAdded -> {
            baseMap["subtitleTrack"] = subtitleTrack.toJson()
        }

        is SourceEvent.SubtitleTrackRemoved -> {
            baseMap["subtitleTrack"] = subtitleTrack.toJson()
        }

        is SourceEvent.SubtitleTrackChanged -> {
            baseMap["oldSubtitleTrack"] = oldSubtitleTrack?.toJson()
            baseMap["newSubtitleTrack"] = newSubtitleTrack?.toJson()
        }

        is SourceEvent.DownloadFinished -> {
            baseMap["downloadTime"] = downloadTime
            baseMap["requestType"] = downloadType.toString()
            baseMap["httpStatus"] = httpStatus
            baseMap["isSuccess"] = isSuccess
            lastRedirectLocation?.let {
                baseMap["lastRedirectLocation"] = it
            }
            baseMap["size"] = size.toDouble()
            baseMap["url"] = url
        }

        is SourceEvent.VideoDownloadQualityChanged -> {
            baseMap["newVideoQuality"] = newVideoQuality?.toJson()
            baseMap["oldVideoQuality"] = oldVideoQuality?.toJson()
        }

        is SourceEvent.MetadataParsed -> {
            baseMap["metadataType"] = type.toMetadataTypeString()
            baseMap["metadata"] = metadata.toJson(type)
        }

        else -> {
            // Event is not supported yet or does not have any additional data
        }
    }
    return baseMap.filterNotNullValues()
}

fun Event.toJson(): Map<String, Any> = when (this) {
    is PlayerEvent -> toJson()
    is SourceEvent -> toJson()
    else -> throw IllegalArgumentException("Unsupported event: ${javaClass.name}")
}

@OptIn(ExperimentalBitmovinApi::class)
fun PlayerEvent.toJson(): Map<String, Any> {
    val baseMap = mutableMapOf<String, Any?>(
        "name" to getName(),
        "timestamp" to timestamp.toDouble(),
    )

    when (this) {
        is PlayerEvent.Error -> {
            baseMap["code"] = code.value
            baseMap["message"] = message
            deficiencyData?.toJson()?.let { baseMap["data"] = it }
        }

        is PlayerEvent.Warning -> {
            baseMap["code"] = code.value
            baseMap["message"] = message
            deficiencyData?.toJson()?.let { baseMap["data"] = it }
        }

        is PlayerEvent.Play -> {
            baseMap["time"] = time
        }

        is PlayerEvent.Playing -> {
            baseMap["time"] = time
        }

        is PlayerEvent.Paused -> {
            baseMap["time"] = time
        }

        is PlayerEvent.TimeChanged -> {
            baseMap["currentTime"] = time
        }

        is PlayerEvent.Seek -> {
            baseMap["from"] = from.toJson()
            baseMap["to"] = to.toJson()
        }

        is PlayerEvent.SourceAdded -> {
            baseMap["source"] = source.toJson()
            baseMap["index"] = index
        }

        is PlayerEvent.SourceRemoved -> {
            baseMap["source"] = source.toJson()
            baseMap["index"] = index
        }

        is PlayerEvent.PlaylistTransition -> {
            baseMap["from"] = from.toJson()
            baseMap["to"] = to.toJson()
        }

        is PlayerEvent.TimeShift -> {
            baseMap["position"] = position
            baseMap["targetPosition"] = target
        }

        is PlayerEvent.PlaybackSpeedChanged -> {
            baseMap["from"] = from.toDouble()
            baseMap["to"] = to.toDouble()
        }

        is PlayerEvent.PictureInPictureAvailabilityChanged -> {
            baseMap["isPictureInPictureAvailable"] = isPictureInPictureAvailable
        }

        is PlayerEvent.AdBreakFinished -> {
            baseMap["adBreak"] = adBreak?.toJson()
        }

        is PlayerEvent.AdBreakStarted -> {
            baseMap["adBreak"] = adBreak?.toJson()
        }

        is PlayerEvent.AdClicked -> {
            baseMap["clickThroughUrl"] = clickThroughUrl
        }

        is PlayerEvent.AdError -> {
            baseMap["code"] = code
            baseMap["message"] = message
            baseMap["adConfig"] = adConfig?.toJson()
            baseMap["adItem"] = adItem?.toJson()
        }

        is PlayerEvent.AdFinished -> {
            baseMap["ad"] = ad?.toJson()
        }

        is PlayerEvent.AdManifestLoad -> {
            baseMap["adBreak"] = adBreak?.toJson()
            baseMap["adConfig"] = adConfig.toJson()
        }

        is PlayerEvent.AdManifestLoaded -> {
            baseMap["adBreak"] = adBreak?.toJson()
            baseMap["adConfig"] = adConfig.toJson()
            baseMap["downloadTime"] = downloadTime.toDouble()
        }

        is PlayerEvent.AdQuartile -> {
            baseMap["quartile"] = quartile.toJson()
        }

        is PlayerEvent.AdScheduled -> {
            baseMap["numberOfAds"] = numberOfAds
        }

        is PlayerEvent.AdSkipped -> {
            baseMap["ad"] = ad?.toJson()
        }

        is PlayerEvent.AdStarted -> {
            baseMap["ad"] = ad?.toJson()
            baseMap["clickThroughUrl"] = clickThroughUrl
            baseMap["clientType"] = clientType?.toJson()
            baseMap["duration"] = duration
            baseMap["indexInQueue"] = indexInQueue
            baseMap["position"] = position
            baseMap["skipOffset"] = skipOffset
            baseMap["timeOffset"] = timeOffset
        }

        is PlayerEvent.NonLinearAdStarted -> {
            baseMap["ad"] = ad.toJson()
        }

        is PlayerEvent.NonLinearAdSkipped -> {
            baseMap["ad"] = ad.toJson()
        }

        is PlayerEvent.NonLinearAdFinished -> {
            baseMap["ad"] = ad.toJson()
        }

        is PlayerEvent.VideoPlaybackQualityChanged -> {
            baseMap["newVideoQuality"] = newVideoQuality?.toJson()
            baseMap["oldVideoQuality"] = oldVideoQuality?.toJson()
        }

        is PlayerEvent.CastWaitingForDevice -> {
            baseMap["castPayload"] = castPayload.toJson()
        }

        is PlayerEvent.CastStarted -> {
            baseMap["deviceName"] = deviceName
        }

        is PlayerEvent.CueEnter -> {
            baseMap["start"] = start
            baseMap["end"] = end
            baseMap["text"] = text
            baseMap["image"] = image?.toBase64DataUri()
            cue.html?.let { baseMap["html"] = it }
            baseMap["layout"] = cue.toLayoutJson()
        }

        is PlayerEvent.CueExit -> {
            baseMap["start"] = start
            baseMap["end"] = end
            baseMap["text"] = text
            baseMap["image"] = image?.toBase64DataUri()
            cue.html?.let { baseMap["html"] = it }
            baseMap["layout"] = cue.toLayoutJson()
        }

        is PlayerEvent.Metadata -> {
            baseMap["metadataType"] = type.toMetadataTypeString()
            baseMap["metadata"] = metadata.toJson(type)
        }

        else -> {
            // Event is not supported yet or does not have any additional data
        }
    }
    return baseMap.filterNotNullValues()
}

fun Map<String, Any?>.toWidevineConfig(): WidevineConfig? = getMap("widevine")?.run {
    WidevineConfig(getString("licenseUrl")).apply {
        withString("preferredSecurityLevel") { preferredSecurityLevel = it }
        withBoolean("shouldKeepDrmSessionsAlive") { shouldKeepDrmSessionsAlive = it }
        withMap("httpHeaders") { httpHeaders = it.mapValues { entry -> entry.value as String }.toMutableMap() }
    }
}

fun String.toThumbnailTrack(): ThumbnailTrack = ThumbnailTrack(this)

fun AudioTrack.toJson(): Map<String, Any> = mapOf(
    "url" to url,
    "label" to label,
    "isDefault" to isDefault,
    "identifier" to id,
    "language" to language,
    "roles" to roles.map { it.toJson() },
    "qualities" to qualities?.map { it.toJson() },
).filterNotNullValues()

fun Map<String, Any?>.toSubtitleTrack(): SubtitleTrack? {
    return SubtitleTrack(
        url = getString("url") ?: return null,
        label = getString("label") ?: return null,
        id = getString("identifier") ?: UUID.randomUUID().toString(),
        isDefault = getBooleanOrNull("isDefault") ?: false,
        language = getString("language"),
        isForced = getBooleanOrNull("isForced") ?: false,
        mimeType = getString("format")?.takeIf { it.isNotEmpty() }?.toSubtitleMimeType(),
    )
}

private fun String.toSubtitleMimeType(): String = when (this) {
    "srt" -> "application/x-subrip"
    "ttml" -> "application/ttml+xml"
    else -> "text/$this"
}

fun SubtitleTrack.toJson(): Map<String, Any> = mapOf(
    "url" to url,
    "label" to label,
    "isDefault" to isDefault,
    "identifier" to id,
    "language" to language,
    "isForced" to isForced,
    "format" to mimeType?.textMimeTypeToJson(),
    "roles" to roles.map { it.toJson() },
).filterNotNullValues()

private fun String.textMimeTypeToJson(): String = split("/").last()

fun AdBreak.toJson(): Map<String, Any> = mapOf(
    "ads" to ads.map { it.toJson() },
    "id" to id,
    "scheduleTime" to scheduleTime,
)

fun Ad.toJson(): Map<String, Any> = mapOf(
    "clickThroughUrl" to clickThroughUrl,
    "data" to data?.toJson(),
    "height" to height,
    "id" to id,
    "isLinear" to isLinear,
    "mediaFileUrl" to mediaFileUrl,
    "width" to width,
).filterNotNullValues()

fun AdData.toJson(): Map<String, Any> = mapOf<String, Any?>(
    "bitrate" to bitrate,
    "maxBitrate" to maxBitrate,
    "mimeType" to mimeType,
    "minBitrate" to minBitrate,
).filterNotNullValues()

fun AdConfig.toJson(): Map<String, Any> = mapOf<String, Any>(
    "replaceContentDuration" to (replaceContentDuration ?: Double.NaN),
)

fun AdItem.toJson(): Map<String, Any> = mapOf(
    "position" to position,
    "sources" to sources.toList().map { it.toJson() },
    "preloadOffset" to preloadOffset,
)

fun AdSource.toJson(): Map<String, Any> = mapOf(
    "tag" to tag,
    "type" to type.toJson(),
)

fun AdSourceType.toJson(): String = when (this) {
    AdSourceType.Bitmovin -> "bitmovin"
    AdSourceType.Ima -> "ima"
    AdSourceType.Unknown -> "unknown"
    AdSourceType.Progressive -> "progressive"
}

fun AdQuartile.toJson(): String = when (this) {
    AdQuartile.FirstQuartile -> "first"
    AdQuartile.MidPoint -> "mid_point"
    AdQuartile.ThirdQuartile -> "third"
}

fun Map<String, Any?>.toAnalyticsConfig(): AnalyticsConfig? = getString("licenseKey")
    ?.let { AnalyticsConfig.Builder(it) }
    ?.apply {
        withBoolean("adTrackingDisabled") { setAdTrackingDisabled(it) }
        withBoolean("randomizeUserId") { setRandomizeUserId(it) }
        withString("retryPolicy") { retryPolicy ->
            when (retryPolicy) {
                "noRetry" -> RetryPolicy.NO_RETRY
                "longTerm" -> RetryPolicy.LONG_TERM
                else -> null
            }?.let { setRetryPolicy(it) }
        }
    }?.build()

fun Map<String, Any?>.toAnalyticsDefaultMetadata(): DefaultMetadata = DefaultMetadata.Builder().apply {
    setCustomData(toAnalyticsCustomData())
    withString("cdnProvider") { setCdnProvider(it) }
    withString("customUserId") { setCustomUserId(it) }
}.build()

fun Map<String, Any?>.toAnalyticsCustomData(): CustomData = CustomData.Builder().apply {
    for (n in 1..30) {
        this[n] = getString("customData$n")
    }
    getString("experimentName")?.let {
        setExperimentName(it)
    }
}.build()

fun CustomData.toJson(): Map<String, Any> {
    val map = mutableMapOf<String, Any?>()
    for (n in 1..30) {
        this[n]?.let { map["customData$n"] = it }
    }
    experimentName?.let { map["experimentName"] = it }
    return map.filterNotNullValues()
}

fun Map<String, Any?>.toAnalyticsSourceMetadata(): SourceMetadata = SourceMetadata(
    title = getString("title"),
    videoId = getString("videoId"),
    cdnProvider = getString("cdnProvider"),
    path = getString("path"),
    isLive = getBooleanOrNull("isLive"),
    customData = toAnalyticsCustomData(),
)

fun SourceMetadata.toJson(): Map<String, Any> {
    val map = customData.toJson().toMutableMap<String, Any?>()
    map["title"] = title
    map["videoId"] = videoId
    map["cdnProvider"] = cdnProvider
    map["path"] = path
    map["isLive"] = isLive
    return map.filterNotNullValues()
}

fun VideoQuality.toJson(): Map<String, Any> = mapOf<String, Any?>(
    "id" to id,
    "label" to label,
    "bitrate" to bitrate,
    "codec" to codec,
    "frameRate" to frameRate.toDouble(),
    "height" to height,
    "width" to width,
    "colorInfo" to mapOf(
        "dynamicRange" to dynamicRange.toJson(),
    ),
).filterNotNullValues()

fun DynamicRange.toJson(): String = when (this) {
    DynamicRange.SDR -> "sdr"
    DynamicRange.HDR -> "hdr"
    DynamicRange.Unknown -> "unknown"
}

fun AudioQuality.toJson(): Map<String, Any> = mapOf<String, Any?>(
    "id" to id,
    "label" to label,
    "bitrate" to bitrate,
    "averageBitrate" to averageBitrate,
    "peakBitrate" to peakBitrate,
    "codec" to codec,
    "channelCount" to channelCount,
).filterNotNullValues()

fun OfflineOptionEntry.toJson(): Map<String, Any> = mapOf(
    "id" to id,
    "language" to language,
).filterNotNullValues()

fun OfflineContentOptions.toJson(): Map<String, Any> = mapOf(
    "audioOptions" to audioOptions.map { it.toJson() },
    "textOptions" to textOptions.map { it.toJson() },
)

fun Thumbnail.toJson(): Map<String, Any> = mapOf(
    "start" to start,
    "end" to end,
    "text" to text,
    "url" to uri.toString(),
    "x" to x,
    "y" to y,
    "width" to width,
    "height" to height,
)

fun Map<String, Any?>.toPictureInPictureConfig(): PictureInPictureConfig = PictureInPictureConfig(
    isEnabled = getBooleanOrNull("isEnabled") ?: false,
    shouldEnterOnBackground = getBooleanOrNull("shouldEnterOnBackground") ?: false,
)

fun List<String>.toPictureInPictureActions(): List<PictureInPictureAction> = mapNotNull {
    runCatching {
        PictureInPictureAction.valueOf(it)
    }.getOrNull()
}

fun Map<String, Any?>.toPlayerViewConfig(): PlayerViewConfig = PlayerViewConfig(
    uiConfig = getMap("uiConfig")?.toUiConfig() ?: UiConfig.WebUi(),
    hideFirstFrame = getBooleanOrNull("hideFirstFrame") ?: false,
    surfaceType = getString("surfaceType")?.toSurfaceType() ?: SurfaceType.SurfaceView,
)

private fun String.toSurfaceType(): SurfaceType? = when (this) {
    "SurfaceView" -> SurfaceType.SurfaceView
    "TextureView" -> SurfaceType.TextureView
    else -> null
}

private fun Map<String, Any?>.toUiConfig(): UiConfig {
    val variant = toVariant() ?: UiConfig.WebUi.Variant.SmallScreenUi
    val focusUiOnInitialization = getBooleanOrNull("focusUiOnInitialization")
    val defaultFocusUiOnInitialization = variant == UiConfig.WebUi.Variant.TvUi

    return UiConfig.WebUi(
        playbackSpeedSelectionEnabled = getBooleanOrNull("playbackSpeedSelectionEnabled") ?: true,
        variant = variant,
        focusUiOnInitialization = focusUiOnInitialization ?: defaultFocusUiOnInitialization,
    )
}

private fun Map<String, Any?>.toVariant(): UiConfig.WebUi.Variant? {
    val uiManagerFactoryFunction = getMap("variant")?.getString("uiManagerFactoryFunction") ?: return null

    return when (uiManagerFactoryFunction) {
        "bitmovin.playerui.UIFactory.buildSmallScreenUI" -> UiConfig.WebUi.Variant.SmallScreenUi
        "bitmovin.playerui.UIFactory.buildTvUI" -> UiConfig.WebUi.Variant.TvUi
        else -> UiConfig.WebUi.Variant.Custom(uiManagerFactoryFunction)
    }
}

private fun Map<String, Any?>.toUserInterfaceTypeFromPlayerConfig(): UserInterfaceType? =
    when (getMap("styleConfig")?.getString("userInterfaceType")) {
        "Subtitle" -> UserInterfaceType.Subtitle
        "Bitmovin" -> UserInterfaceType.Bitmovin
        else -> null
    }

fun String.toUserInterfaceType(): UserInterfaceType? = when (this) {
    "Subtitle" -> UserInterfaceType.Subtitle
    "Bitmovin" -> UserInterfaceType.Bitmovin
    else -> null
}

fun Map<String, Any?>.toRNPlayerViewConfigWrapper() = RNPlayerViewConfigWrapper(
    playerViewConfig = toPlayerViewConfig(),
    pictureInPictureConfig = getMap("pictureInPictureConfig")?.toPictureInPictureConfig(),
)

fun Map<String, Any?>.toRNStyleConfigWrapperFromPlayerConfig(): RNStyleConfigWrapper? {
    return RNStyleConfigWrapper(
        styleConfig = toStyleConfig(),
        userInterfaceType = toUserInterfaceTypeFromPlayerConfig() ?: return null,
    )
}

fun Map<String, Any?>.toLiveConfig(): LiveConfig = LiveConfig().apply {
    withDouble("minTimeshiftBufferDepth") { minTimeShiftBufferDepth = it }
}

fun Map<String, Any?>.toHttpRequest(): HttpRequest? {
    return HttpRequest(
        getString("url") ?: return null,
        getMap("headers")?.toMap(),
        getString("body")?.toByteArrayFromBase64(),
        getString("method") ?: return null,
    )
}

private fun ByteArray.toBase64String(): String {
    return Base64.encodeToString(this, Base64.NO_WRAP)
}

private fun String.toByteArrayFromBase64(): ByteArray = Base64.decode(this, Base64.NO_WRAP)

fun Map<String, Any?>.toHttpResponse(): HttpResponse? {
    return HttpResponse(
        httpRequest = getMap("request")?.toHttpRequest() ?: return null,
        url = getString("url") ?: return null,
        status = getInt("status"),
        headers = getMap("headers")?.toMap() ?: return null,
        body = getString("body")?.toByteArrayFromBase64() ?: return null,
    )
}

fun Map<String, Any?>.toNetworkConfig(appContext: AppContext, scope: CoroutineScope): NetworkConfig =
    NetworkConfig().apply {
        withCallback("preprocessHttpRequest") { callback ->
            preprocessHttpRequestCallback = PreprocessHttpRequestCallback { type, request ->
                scope.future {
                    callback.callSuspending(appContext, type.toJson(), request.toJson()) {
                        @Suppress("UNCHECKED_CAST")
                        (it.toNativeValue() as? Map<String, Any?>)?.toHttpRequest()
                    } ?: request
                }.exceptionally { request }
            }
        }
        withCallback("preprocessHttpResponse") { callback ->
            preprocessHttpResponseCallback = PreprocessHttpResponseCallback { type, response ->
                scope.future {
                    callback.callSuspending(appContext, type.toJson(), response.toJson()) {
                        @Suppress("UNCHECKED_CAST")
                        (it.toNativeValue() as? Map<String, Any?>)?.toHttpResponse()
                    } ?: response
                }.exceptionally { response }
            }
        }
    }

fun HttpRequest.toJson(): Map<String, Any> = mapOf(
    "url" to url,
    "headers" to headers,
    "body" to body?.toBase64String(),
    "method" to method,
).filterNotNullValues()

fun HttpResponse.toJson(): Map<String, Any> = mapOf(
    "request" to httpRequest.toJson(),
    "url" to url,
    "status" to status,
    "headers" to headers,
    "body" to body.toBase64String(),
)

fun HttpRequestType.toJson(): String = toString()

fun DeficiencyData.toJson(): Map<String, Any> {
    val json = mutableMapOf<String, Any>()
    if (this is DeficiencyData.Network) {
        json["httpResponse"] = httpResponse.toJson()
    }
    return json
}

fun MediaType.toJson(): String = when (this) {
    MediaType.Audio -> "audio"
    MediaType.Video -> "video"
}

fun BufferType.toJson(): String = when (this) {
    BufferType.ForwardDuration -> "forwardDuration"
    BufferType.BackwardDuration -> "backwardDuration"
}

fun BufferLevel.toJson(): Map<String, Any> = mapOf(
    "level" to level,
    "targetLevel" to targetLevel,
    "media" to media.toJson(),
    "type" to type.toJson(),
)

fun RNBufferLevels.toJson(): Map<String, Any> = mapOf(
    "audio" to audio.toJson(),
    "video" to video.toJson(),
)

// Extension function to convert string to BufferType
fun String.toBufferTypeOrThrow(): BufferType = when (this.lowercase()) {
    "forwardduration" -> BufferType.ForwardDuration
    "backwardduration" -> BufferType.BackwardDuration
    else -> throw IllegalArgumentException("Unknown buffer type: $this")
}

fun String.toMediaType(): MediaType? = when (this) {
    "audio" -> MediaType.Audio
    "video" -> MediaType.Video
    else -> null
}

data class MediaControlConfig(
    var isEnabled: Boolean = true,
)

fun Map<String, Any?>.toMediaControlConfig(): MediaControlConfig = MediaControlConfig().apply {
    withBoolean("isEnabled") { isEnabled = it }
}

private fun CastPayload.toJson(): Map<String, Any> = mapOf<String, Any?>(
    "currentTime" to currentTime,
    "deviceName" to deviceName,
    "type" to type,
).filterNotNullValues()

fun DecoderContext.toJson(): Map<String, Any> = mapOf(
    "mediaType" to mediaType.name,
    "isAd" to isAd,
)

fun List<MediaCodecInfo>.toJson(): List<Map<String, Any>> = map { it.toJson() }

fun MediaCodecInfo.toJson(): Map<String, Any> = mapOf(
    "name" to name,
    "isSoftware" to isSoftware,
)

fun List<Any?>.toMediaCodecInfoList(): List<MediaCodecInfo> {
    if (isEmpty()) {
        return emptyList()
    }
    val mediaCodecInfoList = mutableListOf<MediaCodecInfo>()
    indices.forEach {
        val info = getMap(it)?.toMediaCodecInfo() ?: return@forEach
        mediaCodecInfoList.add(info)
    }
    return mediaCodecInfoList
}

fun Map<String, Any?>.toMediaCodecInfo(): MediaCodecInfo? {
    val name = getString("name") ?: return null
    val isSoftware = getBooleanOrNull("isSoftware") ?: return null
    return MediaCodecInfo(name, isSoftware)
}

fun MediaTrackRole.toJson(): Map<String, Any> = mapOf(
    "id" to id,
    "schemeIdUri" to schemeIdUri,
    "value" to value,
).filterNotNullValues()

fun String.toMetadataTypeString(): String = when (this) {
    "ID3" -> "ID3"
    "SCTE" -> "SCTE"
    "DATERANGE" -> "DATERANGE"
    "EMSG" -> "EMSG"
    else -> "NONE"
}

fun Metadata.toJson(type: String): Map<String, Any> {
    val entriesArray = (0 until length())
        .mapNotNull { get(it) }
        .map { it.toJson() }

    return mapOf(
        "startTime" to startTime,
        "entries" to entriesArray,
    ).filterNotNullValues()
}

fun Metadata.Entry.toJson(): Map<String, Any> {
    return when (this) {
        is DateRangeMetadata -> this.toJson()
        is EventMessage -> this.toJson()
        is Id3Frame -> this.toJson()
        is ScteMessage -> this.toJson()
        else -> {
            // The Android SDK never emits unrecognized metadata, it filters out unknown
            // metadata types before emitting the event.
            Log.w(
                "JsonConverter",
                "Unsupported metadata entry type: ${this::class.simpleName}. " +
                    "This metadata type is supported on native, but not yet on the React Native SDK",
            )
            mapOf(
                "metadataType" to "NONE",
                "platform" to "android",
            )
        }
    }
}

fun DateRangeMetadata.toJson(): Map<String, Any> {
    // Contrarily to iOS, in Android SDK, startDate is playback seconds
    // relative to source beginning, not absolute wall-clock time.
    val startTime = startDate
    val endSeconds = (duration ?: plannedDuration)?.let { startTime + it }

    val relativeTimeRange = mutableMapOf<String, Any>(
        "start" to startTime,
    )
    if (endSeconds != null) {
        relativeTimeRange["end"] = endSeconds
    }

    return mapOf(
        "metadataType" to "DATERANGE",
        "id" to id,
        "relativeTimeRange" to relativeTimeRange,
        "endOnNext" to endOnNext,
        "attributes" to clientAttributes,
        "classLabel" to classLabel,
        "duration" to duration,
        "plannedDuration" to plannedDuration,
    ).filterNotNullValues()
}

fun EventMessage.toJson(): Map<String, Any> = mapOf(
    "metadataType" to "EMSG",
    "id" to id,
    "schemeIdUri" to schemeIdUri,
    "value" to value,
    "duration" to durationMs?.div(1000.0),
    "messageData" to messageData.toBase64String(),
).filterNotNullValues()

private fun Id3Frame.toJson(): Map<String, Any> = buildMap {
    put("metadataType", "ID3")
    put("id", id)

    when (this@toJson) {
        is TextInformationFrame -> {
            put("frameType", "text")
            put("value", value)
            putIfNotNull("description", description)
        }
        is BinaryFrame -> {
            put("frameType", "binary")
            put("data", data.toBase64String())
        }
        is CommentFrame -> {
            put("frameType", "comment")
            put("language", language)
            putIfNotNull("description", description)
            put("text", text)
        }
        is UrlLinkFrame -> {
            put("frameType", "url")
            put("url", url)
            putIfNotNull("description", description)
        }
        is ApicFrame -> {
            put("frameType", "apic")
            put("mimeType", mimeType)
            putIfNotNull("description", description)
            put("pictureType", pictureType)
            put("pictureData", pictureData.toBase64String())
        }
        is GeobFrame -> {
            put("frameType", "geob")
            put("mimeType", mimeType)
            put("filename", filename)
            putIfNotNull("description", description)
            put("data", data.toBase64String())
        }
        is PrivFrame -> {
            put("frameType", "priv")
            put("owner", owner)
            put("privateData", privateData.toBase64String())
        }
        is ChapterFrame -> {
            put("frameType", "chapter")
            put("chapterId", chapterId)
            put(
                "timeRange",
                mapOf(
                    "start" to startTimeMs,
                    "end" to endTimeMs,
                ),
            )
            put("startOffset", startOffset)
            put("endOffset", endOffset)
            put("subFrames", subFrames.map { it.toJson() })
        }
        is ChapterTocFrame -> {
            put("frameType", "chapterToc")
            put("elementId", elementId)
            put("isRoot", isRoot)
            put("isOrdered", isOrdered)
            put("children", children)
            put(
                "subFrames",
                (0 until subFrameCount)
                    .mapNotNull { getSubFrame(it) }
                    .map { it.toJson() },
            )
        }
    }
}

fun ScteMessage.toJson(): Map<String, Any> = mapOf(
    "metadataType" to "SCTE",
    "key" to key,
    "value" to value,
).filterNotNullValues()

private fun Cue.toLayoutJson(): Map<String, Any>? {
    val line = toLayoutLineJson()
    val position = fractionalPosition.takeIf { it != Cue.DIMEN_UNSET }?.toPercent()
    val size = size.takeIf { it != Cue.DIMEN_UNSET }?.toPercent()
    val bitmapHeight = bitmapHeight.takeIf { it != Cue.DIMEN_UNSET }?.toPercent()
    val textAlign = textAlignment?.toLayoutTextAlignJson()

    return mapOf(
        "line" to line,
        "lineAlign" to lineAnchor.toLayoutLineAlignJson(),
        "position" to position,
        "positionAlign" to positionAnchor.toLayoutPositionAlignJson(),
        "size" to size,
        "bitmapHeight" to bitmapHeight,
        "textAlign" to textAlign,
        "writingMode" to verticalType?.toLayoutWritingModeJson(),
    ).filterNotNullValues().takeIf { it.isNotEmpty() }
}

private fun Cue.toLayoutLineJson(): Map<String, Any>? = when {
    line == Cue.DIMEN_UNSET -> null
    lineType == Cue.LineType.LineTypeNumber -> mapOf("value" to line.toDouble(), "unit" to "line")
    else -> mapOf("value" to line.toPercent(), "unit" to "percent")
}

private fun Float.toPercent(): Double = (this * 100).toDouble()

private fun Cue.AnchorType.toLayoutLineAlignJson(): String? = when (this) {
    Cue.AnchorType.AnchorTypeMiddle -> "center"
    Cue.AnchorType.AnchorTypeEnd -> "end"
    Cue.AnchorType.AnchorTypeStart -> "start"
    Cue.AnchorType.TypeUnset -> null
}

private fun Cue.AnchorType.toLayoutPositionAlignJson(): String? = when (this) {
    Cue.AnchorType.AnchorTypeStart -> "line-left"
    Cue.AnchorType.AnchorTypeMiddle -> "center"
    Cue.AnchorType.AnchorTypeEnd -> "line-right"
    Cue.AnchorType.TypeUnset -> null
}

private fun Cue.VerticalType.toLayoutWritingModeJson(): String? = when (this) {
    Cue.VerticalType.VerticalTypeLeftToRight -> "vertical-lr"
    Cue.VerticalType.VerticalTypeRightToLeft -> "vertical-rl"
    Cue.VerticalType.TypeUnset -> null
}

private fun Alignment.toLayoutTextAlignJson(): String = when (this) {
    Alignment.ALIGN_NORMAL -> "start"
    Alignment.ALIGN_OPPOSITE -> "end"
    Alignment.ALIGN_CENTER -> "center"
}

private fun JavaScriptWeakObject.prepare(appContext: AppContext, data: ByteArray): ByteArray =
    callBlocking(appContext, Base64.encodeToString(data, Base64.NO_WRAP), timeout = 5.seconds) {
        Base64.decode(it.getString(), Base64.NO_WRAP)
    } ?: ByteArray(0)

fun Any?.toReplayMode(): ReplayMode = when (this) {
    null, "playlist" -> ReplayMode.Playlist
    "lastSource" -> ReplayMode.LastSource
    else -> throw IllegalArgumentException("Unknown replay mode")
}

fun Map<String, Any?>.toSourceConfig(appContext: AppContext): SourceConfig? {
    val url = getString("url") ?: return null
    val type = getString("type")?.toSourceType() ?: return null
    return SourceConfig(url, type).apply {
        withMap("drmConfig") { drmConfig = it.toWidevineConfig(appContext) }
        withString("title") { title = it }
        withString("description") { description = it }
        withString("poster") { posterSource = it }
        withBoolean("isPosterPersistent") { isPosterPersistent = it }
        withArray("subtitleTracks") { subtitleTracks ->
            subtitleTracks.indices.forEach { subtitleTrack ->
                subtitleTracks.getMap(subtitleTrack)?.toSubtitleTrack()?.let {
                    addSubtitleTrack(it)
                }
            }
        }
        withString("thumbnailTrack") { thumbnailTrack = it.toThumbnailTrack() }
        withMap("metadata") { metadata = it.toMap() }
        withMap("options") { options = it.toSourceOptions() }
        // Note: cmcdConfig is not yet supported on Android.
    }
}

fun Map<String, Any?>.toWidevineConfig(appContext: AppContext): WidevineConfig? =
    withMap("widevine") { config ->
        WidevineConfig(config.getString("licenseUrl")).apply {
            config.withString("preferredSecurityLevel") { preferredSecurityLevel = it }
            config.withBoolean("shouldKeepDrmSessionsAlive") { shouldKeepDrmSessionsAlive = it }
            config.withMap("httpHeaders") {
                httpHeaders = it.mapValues { entry -> entry.value as String }.toMutableMap()
            }
            config.withCallback("prepareMessage") { callback ->
                prepareMessageCallback = PrepareMessageCallback {
                    callback.prepare(appContext, it)
                }
            }
            config.withCallback("prepareLicense") { callback ->
                prepareLicenseCallback = PrepareLicenseCallback {
                    callback.prepare(appContext, it)
                }
            }
        }
    }

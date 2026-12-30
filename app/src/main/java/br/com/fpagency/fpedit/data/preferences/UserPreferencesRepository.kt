package br.com.fpagency.fpedit.data.preferences

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import br.com.fpagency.fpedit.core.auth.AuthMethod
import br.com.fpagency.fpedit.core.auth.UserProfile
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQuality
import br.com.fpagency.fpedit.core.morphic.performance.MorphicQualityMode
import br.com.fpagency.fpedit.core.morphic.theme.MorphicUserPreferences
import br.com.fpagency.fpedit.core.morphic.tokens.MorphicThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fpedit_user_preferences"
)

data class UserPreferences(
    val displayName: String = "Criador FPEdit",
    val handle: String = "@criador.fpedit",
    val bio: String = "Editor de vídeo e conteúdo",
    val avatarUri: String? = null,
    val authUid: String? = null,
    val authEmail: String? = null,
    val authDisplayName: String? = null,
    val authCustomDisplayName: String? = null,
    val authPhotoUrl: String? = null,
    val authCustomPhotoUrl: String? = null,
    val authRole: String? = null,
    val authLevel: String? = null,
    val authStatus: String? = null,
    val authEmailVerified: Boolean = false,
    val lastAuthMethod: String? = null,
    val defaultResolution: String = "1080p",
    val defaultFrameRate: Int = 30,
    val defaultCodec: String = "h264",
    val defaultBitrateMbps: Int = 15,
    val defaultAspectRatio: String = "auto",
    val autoSaveDraft: Boolean = true,
    val snapGuidesEnabled: Boolean = true,
    val highQualityPreview: Boolean = true,
    val lastAdDirectLinkShownAtMs: Long = 0L,
    val morphicEnabled: Boolean = true,
    val morphicThemeMode: String = "dark",
    val morphicQualityMode: String = "auto",
    val morphicHapticsEnabled: Boolean = true,
    val morphicReduceMotion: Boolean = false,
    val subscriptionPlan: String = "free",
    val creditsBalance: Int = 0,
    val subscriptionMonthlyQuota: Int = 0,
    val subscriptionBillingCycle: String = "monthly",
    val subscriptionExpiresAtMs: Long = 0L,
    val isSubscriptionAdmin: Boolean = false,
    val pendingBillingOrderNsu: String? = null,
    val pendingBillingCheckoutUrl: String? = null
)

fun UserPreferences.hasActivePaidPlan(nowMs: Long = System.currentTimeMillis()): Boolean {
    if (isSubscriptionAdmin || subscriptionPlan.equals("admin", ignoreCase = true)) {
        return true
    }
    val normalizedPlan = subscriptionPlan.lowercase()
    val isPaidTier = normalizedPlan == "creator" || normalizedPlan == "pro" || normalizedPlan == "studio"
    if (!isPaidTier) return false
    return subscriptionExpiresAtMs <= 0L || subscriptionExpiresAtMs > nowMs
}

fun UserPreferences.formattedPlanBadge(nowMs: Long = System.currentTimeMillis()): String {
    if (isSubscriptionAdmin || subscriptionPlan.equals("admin", ignoreCase = true)) {
        return "ADMIN"
    }
    if (!hasActivePaidPlan(nowMs)) {
        return "PRO"
    }
    return when (subscriptionPlan.lowercase()) {
        "studio" -> "STUDIO"
        "pro" -> "PRO"
        "creator" -> "CREATOR"
        else -> "PRO"
    }
}

fun UserPreferences.toMorphicUserPreferences(): MorphicUserPreferences {
    val themeMode = when (morphicThemeMode) {
        "light" -> MorphicThemeMode.Light
        "amoled" -> MorphicThemeMode.Amoled
        "high_contrast" -> MorphicThemeMode.HighContrast
        "adaptive" -> MorphicThemeMode.Adaptive
        else -> MorphicThemeMode.Dark
    }
    val qualityMode = when (morphicQualityMode) {
        "essential" -> MorphicQualityMode.Fixed(MorphicQuality.Essential)
        "balanced" -> MorphicQualityMode.Fixed(MorphicQuality.Balanced)
        "advanced" -> MorphicQualityMode.Fixed(MorphicQuality.Advanced)
        "ultra" -> MorphicQualityMode.Fixed(MorphicQuality.Ultra)
        else -> MorphicQualityMode.Auto
    }
    return MorphicUserPreferences(
        hapticsEnabled = morphicHapticsEnabled,
        reduceMotion = morphicReduceMotion,
        qualityMode = qualityMode,
        themeMode = themeMode
    )
}

fun UserPreferences.toCachedUserProfileOrNull(): UserProfile? {
    val uid = authUid?.takeIf { it.isNotBlank() } ?: return null
    val resolvedName = authCustomDisplayName?.takeIf { it.isNotBlank() } ?: authDisplayName
    return UserProfile(
        uid = uid,
        email = authEmail,
        displayName = UserProfile.resolveDisplayName(resolvedName, authEmail),
        photoUrl = authPhotoUrl,
        emailVerified = authEmailVerified,
        customDisplayName = authCustomDisplayName,
        customPhotoUrl = authCustomPhotoUrl,
        role = authRole,
        level = authLevel,
        status = authStatus
    )
}

@Singleton
class UserPreferencesRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val HANDLE = stringPreferencesKey("handle")
        val BIO = stringPreferencesKey("bio")
        val AVATAR_URI = stringPreferencesKey("avatar_uri")
        val AUTH_UID = stringPreferencesKey("auth_uid")
        val AUTH_EMAIL = stringPreferencesKey("auth_email")
        val AUTH_DISPLAY_NAME = stringPreferencesKey("auth_display_name")
        val AUTH_CUSTOM_DISPLAY_NAME = stringPreferencesKey("auth_custom_display_name")
        val AUTH_PHOTO_URL = stringPreferencesKey("auth_photo_url")
        val AUTH_CUSTOM_PHOTO_URL = stringPreferencesKey("auth_custom_photo_url")
        val AUTH_ROLE = stringPreferencesKey("auth_role")
        val AUTH_LEVEL = stringPreferencesKey("auth_level")
        val AUTH_STATUS = stringPreferencesKey("auth_status")
        val AUTH_EMAIL_VERIFIED = booleanPreferencesKey("auth_email_verified")
        val LAST_AUTH_METHOD = stringPreferencesKey("last_auth_method")
        val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
        val DEFAULT_FRAME_RATE = intPreferencesKey("default_frame_rate")
        val DEFAULT_CODEC = stringPreferencesKey("default_codec")
        val DEFAULT_BITRATE_MBPS = intPreferencesKey("default_bitrate_mbps")
        val DEFAULT_ASPECT_RATIO = stringPreferencesKey("default_aspect_ratio")
        val AUTO_SAVE_DRAFT = booleanPreferencesKey("auto_save_draft")
        val SNAP_GUIDES = booleanPreferencesKey("snap_guides_enabled")
        val HIGH_QUALITY_PREVIEW = booleanPreferencesKey("high_quality_preview")
        val LAST_AD_DIRECT_LINK_SHOWN_AT_MS = longPreferencesKey("last_ad_direct_link_shown_at_ms")
        val MORPHIC_ENABLED = booleanPreferencesKey("morphic_enabled")
        val MORPHIC_THEME_MODE = stringPreferencesKey("morphic_theme_mode")
        val MORPHIC_QUALITY_MODE = stringPreferencesKey("morphic_quality_mode")
        val MORPHIC_HAPTICS_ENABLED = booleanPreferencesKey("morphic_haptics_enabled")
        val MORPHIC_REDUCE_MOTION = booleanPreferencesKey("morphic_reduce_motion")
        val SUBSCRIPTION_PLAN = stringPreferencesKey("subscription_plan")
        val CREDITS_BALANCE = intPreferencesKey("credits_balance")
        val SUBSCRIPTION_MONTHLY_QUOTA = intPreferencesKey("subscription_monthly_quota")
        val SUBSCRIPTION_BILLING_CYCLE = stringPreferencesKey("subscription_billing_cycle")
        val SUBSCRIPTION_EXPIRES_AT_MS = longPreferencesKey("subscription_expires_at_ms")
        val IS_SUBSCRIPTION_ADMIN = booleanPreferencesKey("is_subscription_admin")
        val PENDING_BILLING_ORDER_NSU = stringPreferencesKey("pending_billing_order_nsu")
        val PENDING_BILLING_CHECKOUT_URL = stringPreferencesKey("pending_billing_checkout_url")
    }

    val userPreferences: Flow<UserPreferences> = context.userPrefsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                displayName = prefs[Keys.DISPLAY_NAME]?.takeIf { it.isNotBlank() } ?: "Criador FPEdit",
                handle = prefs[Keys.HANDLE]?.takeIf { it.isNotBlank() } ?: "@criador.fpedit",
                bio = prefs[Keys.BIO] ?: "Editor de vídeo e conteúdo",
                avatarUri = prefs[Keys.AVATAR_URI]?.takeIf { it.isNotBlank() },
                authUid = prefs[Keys.AUTH_UID]?.takeIf { it.isNotBlank() },
                authEmail = prefs[Keys.AUTH_EMAIL]?.takeIf { it.isNotBlank() },
                authDisplayName = prefs[Keys.AUTH_DISPLAY_NAME]?.takeIf { it.isNotBlank() },
                authCustomDisplayName = prefs[Keys.AUTH_CUSTOM_DISPLAY_NAME]?.takeIf { it.isNotBlank() },
                authPhotoUrl = prefs[Keys.AUTH_PHOTO_URL]?.takeIf { it.isNotBlank() },
                authCustomPhotoUrl = prefs[Keys.AUTH_CUSTOM_PHOTO_URL]?.takeIf { it.isNotBlank() },
                authRole = prefs[Keys.AUTH_ROLE]?.takeIf { it.isNotBlank() },
                authLevel = prefs[Keys.AUTH_LEVEL]?.takeIf { it.isNotBlank() },
                authStatus = prefs[Keys.AUTH_STATUS]?.takeIf { it.isNotBlank() },
                authEmailVerified = prefs[Keys.AUTH_EMAIL_VERIFIED] ?: false,
                lastAuthMethod = prefs[Keys.LAST_AUTH_METHOD]?.takeIf { it.isNotBlank() },
                defaultResolution = prefs[Keys.DEFAULT_RESOLUTION] ?: "1080p",
                defaultFrameRate = prefs[Keys.DEFAULT_FRAME_RATE] ?: 30,
                defaultCodec = prefs[Keys.DEFAULT_CODEC] ?: "h264",
                defaultBitrateMbps = prefs[Keys.DEFAULT_BITRATE_MBPS] ?: 15,
                defaultAspectRatio = prefs[Keys.DEFAULT_ASPECT_RATIO] ?: "auto",
                autoSaveDraft = prefs[Keys.AUTO_SAVE_DRAFT] ?: true,
                snapGuidesEnabled = prefs[Keys.SNAP_GUIDES] ?: true,
                highQualityPreview = prefs[Keys.HIGH_QUALITY_PREVIEW] ?: true,
                lastAdDirectLinkShownAtMs = prefs[Keys.LAST_AD_DIRECT_LINK_SHOWN_AT_MS] ?: 0L,
                morphicEnabled = prefs[Keys.MORPHIC_ENABLED] ?: true,
                morphicThemeMode = prefs[Keys.MORPHIC_THEME_MODE] ?: "dark",
                morphicQualityMode = prefs[Keys.MORPHIC_QUALITY_MODE] ?: "auto",
                morphicHapticsEnabled = prefs[Keys.MORPHIC_HAPTICS_ENABLED] ?: true,
                morphicReduceMotion = prefs[Keys.MORPHIC_REDUCE_MOTION] ?: false,
                subscriptionPlan = prefs[Keys.SUBSCRIPTION_PLAN]?.takeIf { it.isNotBlank() } ?: "free",
                creditsBalance = (prefs[Keys.CREDITS_BALANCE] ?: 0).coerceAtLeast(0),
                subscriptionMonthlyQuota = (prefs[Keys.SUBSCRIPTION_MONTHLY_QUOTA] ?: 0).coerceAtLeast(0),
                subscriptionBillingCycle = prefs[Keys.SUBSCRIPTION_BILLING_CYCLE]?.takeIf { it.isNotBlank() } ?: "monthly",
                subscriptionExpiresAtMs = prefs[Keys.SUBSCRIPTION_EXPIRES_AT_MS] ?: 0L,
                isSubscriptionAdmin = prefs[Keys.IS_SUBSCRIPTION_ADMIN] ?: false,
                pendingBillingOrderNsu = prefs[Keys.PENDING_BILLING_ORDER_NSU]?.takeIf { it.isNotBlank() },
                pendingBillingCheckoutUrl = prefs[Keys.PENDING_BILLING_CHECKOUT_URL]?.takeIf { it.isNotBlank() }
            )
        }

    val lastAuthMethod: Flow<AuthMethod?> = userPreferences.map { prefs ->
        AuthMethod.fromStorageKey(prefs.lastAuthMethod)
    }

    suspend fun saveLastAuthMethod(method: AuthMethod) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.LAST_AUTH_METHOD] = method.storageKey
        }
    }

    suspend fun getSnapshot(): UserPreferences = userPreferences.first()

    suspend fun getLastAdDirectLinkShownAtMs(): Long {
        return getSnapshot().lastAdDirectLinkShownAtMs
    }

    suspend fun setLastAdDirectLinkShownAtMs(timestampMs: Long) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.LAST_AD_DIRECT_LINK_SHOWN_AT_MS] = timestampMs
        }
    }

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        bio: String
    ) {
        val sanitizedName = displayName.trim().ifEmpty { "Criador FPEdit" }
        val sanitizedHandle = handle.trim().let { raw ->
            if (raw.isEmpty()) "@criador.fpedit"
            else if (raw.startsWith("@")) raw else "@$raw"
        }
        val sanitizedBio = bio.trim()

        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = sanitizedName
            prefs[Keys.HANDLE] = sanitizedHandle
            prefs[Keys.BIO] = sanitizedBio
        }
    }

    suspend fun updateAvatarUri(uriString: String?) {
        if (!uriString.isNullOrBlank()) {
            try {
                val uri = Uri.parse(uriString)
                if (uri.scheme == "content") {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            } catch (_: Exception) {}
        }
        context.userPrefsDataStore.edit { prefs ->
            if (uriString.isNullOrBlank()) {
                prefs.remove(Keys.AVATAR_URI)
            } else {
                prefs[Keys.AVATAR_URI] = uriString
            }
        }
    }

    suspend fun saveAuthProfile(profile: UserProfile) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.AUTH_UID] = profile.uid
            if (!profile.email.isNullOrBlank()) {
                prefs[Keys.AUTH_EMAIL] = profile.email
            } else {
                prefs.remove(Keys.AUTH_EMAIL)
            }
            prefs[Keys.AUTH_DISPLAY_NAME] = profile.displayName
            if (!profile.customDisplayName.isNullOrBlank()) {
                prefs[Keys.AUTH_CUSTOM_DISPLAY_NAME] = profile.customDisplayName
            } else {
                prefs.remove(Keys.AUTH_CUSTOM_DISPLAY_NAME)
            }
            if (!profile.photoUrl.isNullOrBlank()) {
                prefs[Keys.AUTH_PHOTO_URL] = profile.photoUrl
            } else {
                prefs.remove(Keys.AUTH_PHOTO_URL)
            }
            if (!profile.customPhotoUrl.isNullOrBlank()) {
                prefs[Keys.AUTH_CUSTOM_PHOTO_URL] = profile.customPhotoUrl
            } else {
                prefs.remove(Keys.AUTH_CUSTOM_PHOTO_URL)
            }
            if (!profile.role.isNullOrBlank()) {
                prefs[Keys.AUTH_ROLE] = profile.role
            } else {
                prefs.remove(Keys.AUTH_ROLE)
            }
            if (!profile.level.isNullOrBlank()) {
                prefs[Keys.AUTH_LEVEL] = profile.level
            } else {
                prefs.remove(Keys.AUTH_LEVEL)
            }
            if (!profile.status.isNullOrBlank()) {
                prefs[Keys.AUTH_STATUS] = profile.status
            } else {
                prefs.remove(Keys.AUTH_STATUS)
            }
            prefs[Keys.AUTH_EMAIL_VERIFIED] = profile.emailVerified
        }
    }

    suspend fun clearAuthSession() {
        context.userPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.AUTH_UID)
            prefs.remove(Keys.AUTH_EMAIL)
            prefs.remove(Keys.AUTH_DISPLAY_NAME)
            prefs.remove(Keys.AUTH_CUSTOM_DISPLAY_NAME)
            prefs.remove(Keys.AUTH_PHOTO_URL)
            prefs.remove(Keys.AUTH_CUSTOM_PHOTO_URL)
            prefs.remove(Keys.AUTH_ROLE)
            prefs.remove(Keys.AUTH_LEVEL)
            prefs.remove(Keys.AUTH_STATUS)
            prefs.remove(Keys.AUTH_EMAIL_VERIFIED)
            prefs.remove(Keys.SUBSCRIPTION_PLAN)
            prefs.remove(Keys.CREDITS_BALANCE)
            prefs.remove(Keys.SUBSCRIPTION_MONTHLY_QUOTA)
            prefs.remove(Keys.SUBSCRIPTION_BILLING_CYCLE)
            prefs.remove(Keys.SUBSCRIPTION_EXPIRES_AT_MS)
            prefs.remove(Keys.IS_SUBSCRIPTION_ADMIN)
            prefs.remove(Keys.PENDING_BILLING_ORDER_NSU)
            prefs.remove(Keys.PENDING_BILLING_CHECKOUT_URL)
        }
    }

    suspend fun saveSubscriptionStatus(
        plan: String,
        creditsBalance: Int,
        monthlyQuota: Int,
        billingCycle: String,
        expiresAtMs: Long?,
        isAdmin: Boolean
    ) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.SUBSCRIPTION_PLAN] = plan.ifBlank { "free" }.lowercase()
            prefs[Keys.CREDITS_BALANCE] = creditsBalance.coerceAtLeast(0)
            prefs[Keys.SUBSCRIPTION_MONTHLY_QUOTA] = monthlyQuota.coerceAtLeast(0)
            prefs[Keys.SUBSCRIPTION_BILLING_CYCLE] = billingCycle.ifBlank { "monthly" }.lowercase()
            prefs[Keys.SUBSCRIPTION_EXPIRES_AT_MS] = expiresAtMs ?: 0L
            prefs[Keys.IS_SUBSCRIPTION_ADMIN] = isAdmin
        }
    }

    suspend fun updateCachedCreditsBalance(creditsBalance: Int) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.CREDITS_BALANCE] = creditsBalance.coerceAtLeast(0)
        }
    }

    suspend fun savePendingBillingOrder(orderNsu: String?, checkoutUrl: String?) {
        context.userPrefsDataStore.edit { prefs ->
            if (orderNsu.isNullOrBlank()) {
                prefs.remove(Keys.PENDING_BILLING_ORDER_NSU)
            } else {
                prefs[Keys.PENDING_BILLING_ORDER_NSU] = orderNsu
            }
            if (checkoutUrl.isNullOrBlank()) {
                prefs.remove(Keys.PENDING_BILLING_CHECKOUT_URL)
            } else {
                prefs[Keys.PENDING_BILLING_CHECKOUT_URL] = checkoutUrl
            }
        }
    }

    suspend fun hasActivePaidSubscription(nowMs: Long = System.currentTimeMillis()): Boolean {
        return getSnapshot().hasActivePaidPlan(nowMs)
    }

    suspend fun updateDefaultExportQuality(
        resolution: String,
        frameRate: Int,
        codec: String,
        bitrateMbps: Int
    ) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_RESOLUTION] = resolution
            prefs[Keys.DEFAULT_FRAME_RATE] = frameRate
            prefs[Keys.DEFAULT_CODEC] = codec
            prefs[Keys.DEFAULT_BITRATE_MBPS] = bitrateMbps.coerceIn(5, 100)
        }
    }

    suspend fun updateDefaultAspectRatio(aspectRatio: String) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_ASPECT_RATIO] = aspectRatio
        }
    }

    suspend fun updateEditorSwitches(
        autoSaveDraft: Boolean? = null,
        snapGuidesEnabled: Boolean? = null,
        highQualityPreview: Boolean? = null
    ) {
        context.userPrefsDataStore.edit { prefs ->
            autoSaveDraft?.let { prefs[Keys.AUTO_SAVE_DRAFT] = it }
            snapGuidesEnabled?.let { prefs[Keys.SNAP_GUIDES] = it }
            highQualityPreview?.let { prefs[Keys.HIGH_QUALITY_PREVIEW] = it }
        }
    }

    suspend fun updateMorphicPreferences(
        enabled: Boolean? = null,
        themeMode: String? = null,
        qualityMode: String? = null,
        hapticsEnabled: Boolean? = null,
        reduceMotion: Boolean? = null
    ) {
        context.userPrefsDataStore.edit { prefs ->
            enabled?.let { prefs[Keys.MORPHIC_ENABLED] = it }
            themeMode?.let { prefs[Keys.MORPHIC_THEME_MODE] = it }
            qualityMode?.let { prefs[Keys.MORPHIC_QUALITY_MODE] = it }
            hapticsEnabled?.let { prefs[Keys.MORPHIC_HAPTICS_ENABLED] = it }
            reduceMotion?.let { prefs[Keys.MORPHIC_REDUCE_MOTION] = it }
        }
    }

    suspend fun resetDefaults() {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_RESOLUTION] = "1080p"
            prefs[Keys.DEFAULT_FRAME_RATE] = 30
            prefs[Keys.DEFAULT_CODEC] = "h264"
            prefs[Keys.DEFAULT_BITRATE_MBPS] = 15
            prefs[Keys.DEFAULT_ASPECT_RATIO] = "auto"
            prefs[Keys.AUTO_SAVE_DRAFT] = true
            prefs[Keys.SNAP_GUIDES] = true
            prefs[Keys.HIGH_QUALITY_PREVIEW] = true
            prefs[Keys.MORPHIC_ENABLED] = true
            prefs[Keys.MORPHIC_THEME_MODE] = "dark"
            prefs[Keys.MORPHIC_QUALITY_MODE] = "auto"
            prefs[Keys.MORPHIC_HAPTICS_ENABLED] = true
            prefs[Keys.MORPHIC_REDUCE_MOTION] = false
        }
    }

    suspend fun calculateCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        directorySize(context.cacheDir) + (context.externalCacheDir?.let { directorySize(it) } ?: 0L)
    }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        deleteChildren(context.cacheDir)
        context.externalCacheDir?.let { deleteChildren(it) }
        calculateCacheSizeBytes()
    }

    private fun directorySize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        val files = dir.listFiles() ?: return 0L
        var total = 0L
        for (file in files) {
            total += if (file.isDirectory) directorySize(file) else file.length()
        }
        return total
    }

    private fun deleteChildren(dir: File?) {
        if (dir == null || !dir.exists()) return
        val files = dir.listFiles() ?: return
        for (file in files) {
            if (file.isDirectory) {
                deleteChildren(file)
            }
            try {
                file.delete()
            } catch (_: Exception) {}
        }
    }
}

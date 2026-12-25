package eu.kanade.tachiyomi.data.sync.service

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.api.client.auth.oauth2.TokenResponseException
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeTokenRequest
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets
import com.google.api.client.googleapis.auth.oauth2.GoogleCredential
import com.google.api.client.googleapis.auth.oauth2.GoogleTokenResponse
import com.google.api.client.http.ByteArrayContent
import com.google.api.client.http.GenericUrl
import com.google.api.client.http.InputStreamContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import com.google.api.services.drive.model.File
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.models.Backup
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import logcat.logcat
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

class GoogleDriveSyncService(context: Context, json: Json, syncPreferences: SyncPreferences) : SyncService(
    context,
    json,
    syncPreferences,
) {
    constructor(context: Context) : this(
        context,
        Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        },
        Injekt.get<SyncPreferences>(),
    )

    enum class DeleteSyncDataStatus {
        NOT_INITIALIZED,
        NO_FILES,
        SUCCESS,
        ERROR,
    }

    private val remoteFileName = "Chimahon_sync.proto.gz"

    private val googleDriveService = GoogleDriveService(context)

    private val protoBuf: ProtoBuf = Injekt.get()

    override suspend fun doSync(syncData: SyncData): Backup? {
        beforeSync()

        try {
            return withIOContext {
                val remoteSData = pullSyncData()

                if (remoteSData != null) {
                    // Get local unique device ID
                    val localDeviceId = syncPreferences.uniqueDeviceID()
                    val lastSyncDeviceId = remoteSData.deviceId

                    // Log the device IDs
                    logcat(LogPriority.DEBUG, "SyncService") {
                        "Local device ID: $localDeviceId, Last sync device ID: $lastSyncDeviceId"
                    }

                    // check if the last sync was done by the same device if so overwrite the remote data with the local data
                    if (lastSyncDeviceId == localDeviceId) {
                        pushSyncData(syncData)
                        syncData.backup
                    } else {
                        // Merge the local and remote sync data
                        val mergedSyncData = mergeSyncData(syncData, remoteSData)
                        pushSyncData(mergedSyncData)
                        mergedSyncData.backup
                    }
                } else {
                    pushSyncData(syncData)
                    syncData.backup
                }
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, "SyncService", throwable = e) { "Error syncing with Google Drive: ${e.message}" }
            throw e
        }
    }

    private suspend fun beforeSync() {
        googleDriveService.refreshToken()
    }

    private fun pullSyncData(): SyncData? {
        val drive = googleDriveService.driveService
            ?: throw Exception(context.stringResource(SYMR.strings.google_drive_not_signed_in))

        val fileList = getAppDataFileList(drive)
        if (fileList.isEmpty()) {
            logcat(LogPriority.INFO) { "No files found in app data" }
            return null
        }

        val gdriveFileId = fileList[0].id
        logcat(LogPriority.DEBUG) { "Google Drive File ID: $gdriveFileId" }

        try {
            drive.files().get(gdriveFileId).executeMediaAsInputStream().use { inputStream ->
                GZIPInputStream(inputStream).use { gzipInputStream ->
                    val byteArray = gzipInputStream.readBytes()
                    val backup = protoBuf.decodeFromByteArray(Backup.serializer(), byteArray)
                    val deviceId = fileList[0].appProperties["deviceId"] ?: ""
                    return SyncData(deviceId = deviceId, backup = backup)
                }
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, throwable = e) { "Error downloading file" }
            throw Exception("Failed to download sync data: ${e.message}", e)
        }
    }

    // EaZy Nuvio+ / Chimanew -->
    private suspend fun pushSyncData(syncData: SyncData) = withIOContext {
        val drive = googleDriveService.driveService
            ?: throw Exception(context.stringResource(SYMR.strings.google_drive_not_signed_in))

        val fileList = getAppDataFileList(drive)
        val backup = syncData.backup ?: return@withIOContext

        val byteArray = protoBuf.encodeToByteArray(Backup.serializer(), backup)
        if (byteArray.isEmpty()) {
            throw IllegalStateException(context.stringResource(MR.strings.empty_backup_error))
        }

        val compressedBytes = ByteArrayOutputStream().use { baos ->
            GZIPOutputStream(baos).use { gzipOutputStream ->
                gzipOutputStream.write(byteArray)
            }
            baos.toByteArray()
        }

        val mediaContent = ByteArrayContent("application/octet-stream", compressedBytes)

        if (fileList.isNotEmpty()) {
            val fileId = fileList[0].id
            val fileMetadata = File().apply {
                name = remoteFileName
                mimeType = "application/octet-stream"
                appProperties = mapOf("deviceId" to syncData.deviceId)
            }
            drive.files().update(fileId, fileMetadata, mediaContent).execute()
            logcat(LogPriority.DEBUG) {
                "Updated existing sync data file in Google Drive with file ID: $fileId"
            }
        } else {
            val fileMetadata = File().apply {
                name = remoteFileName
                mimeType = "application/octet-stream"
                parents = listOf("appDataFolder")
                appProperties = mapOf("deviceId" to syncData.deviceId)
            }
            val uploadedFile = drive.files().create(fileMetadata, mediaContent)
                .setFields("id")
                .execute()
            logcat(LogPriority.DEBUG) {
                "Created new sync data file in Google Drive with file ID: ${uploadedFile.id}"
            }
        }
    }

    private fun getAppDataFileList(drive: Drive): MutableList<File> {
        try {
            // Search for the existing file by name in the appData folder
            val query = "name = '$remoteFileName' and trashed = false"
            val fileList = drive.files()
                .list()
                .setSpaces("appDataFolder")
                .setQ(query)
                .setFields("files(id, name, createdTime, appProperties)")
                .execute()
                .files
            logcat { "AppData folder file list: $fileList" }

            return fileList
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, throwable = e) { "Error no sync data found in appData folder" }
            return mutableListOf()
        }
    }
    // EaZy Nuvio+ / Chimanew <--

    suspend fun deleteSyncDataFromGoogleDrive(): DeleteSyncDataStatus {
        val drive = googleDriveService.driveService

        if (drive == null) {
            logcat(LogPriority.ERROR) { "Google Drive service not initialized" }
            return DeleteSyncDataStatus.NOT_INITIALIZED
        }
        googleDriveService.refreshToken()

        return withIOContext {
            try {
                val appDataFileList = getAppDataFileList(drive)

                if (appDataFileList.isEmpty()) {
                    this@GoogleDriveSyncService
                        .logcat(LogPriority.DEBUG) { "No sync data file found in appData folder of Google Drive" }
                    DeleteSyncDataStatus.NO_FILES
                } else {
                    for (file in appDataFileList) {
                        drive.files().delete(file.id).execute()
                        this@GoogleDriveSyncService.logcat(
                            LogPriority.DEBUG,
                        ) { "Deleted sync data file in appData folder of Google Drive with file ID: ${file.id}" }
                    }
                    DeleteSyncDataStatus.SUCCESS
                }
            } catch (e: Exception) {
                this@GoogleDriveSyncService.logcat(LogPriority.ERROR, throwable = e) {
                    "Error occurred while interacting with Google Drive"
                }
                DeleteSyncDataStatus.ERROR
            }
        }
    }
}

class GoogleDriveConfigurationException(message: String, cause: Throwable? = null) : IllegalStateException(message, cause)

class GoogleDriveService(private val context: Context) {
    var driveService: Drive? = null
    companion object {
        const val REDIRECT_URI = "app.chimanew.google.oauth:/oauth2redirect"
        private const val CLIENT_SECRETS_FILE = "client_secrets.json"
        private const val TOKEN_SERVER_URL = "https://oauth2.googleapis.com/token"
        private const val FALLBACK_TOKEN_SERVER_URL = "https://www.googleapis.com/oauth2/v4/token"
    }
    private val syncPreferences = Injekt.get<SyncPreferences>()

    init {
        initGoogleDriveService()
    }

    private fun getRedirectUri(secrets: GoogleClientSecrets): String {
        val registeredCustom = secrets.details?.redirectUris?.firstOrNull { uri ->
            uri.isNotBlank() &&
                !uri.startsWith("http://localhost", ignoreCase = true) &&
                !uri.startsWith("urn:ietf:wg:oauth", ignoreCase = true)
        }
        if (!registeredCustom.isNullOrBlank()) {
            return registeredCustom
        }
        val clientId = secrets.details?.clientId ?: return REDIRECT_URI
        val prefix = clientId.substringBefore(".apps.googleusercontent.com")
        return if (prefix != clientId) {
            "com.googleusercontent.apps.$prefix:/oauth2redirect"
        } else {
            secrets.details?.redirectUris?.firstOrNull() ?: REDIRECT_URI
        }
    }

    /**
     * Initializes the Google Drive service by obtaining the access token and refresh token from the SyncPreferences
     * and setting up the service using the obtained tokens.
     */
    private fun initGoogleDriveService() {
        val accessToken = syncPreferences.googleDriveAccessToken().get()
        val refreshToken = syncPreferences.googleDriveRefreshToken().get()

        if (accessToken == "" || refreshToken == "") {
            driveService = null
            return
        }

        try {
            setupGoogleDriveService(accessToken, refreshToken)
        } catch (e: GoogleDriveConfigurationException) {
            driveService = null
            logcat(LogPriority.ERROR, throwable = e) { "Google Drive sync is not configured" }
        }
    }

    /**
     * Launches an Intent to open the user's default browser for Google Drive sign-in.
     * The Intent carries the authorization URL, which prompts the user to sign in
     * and grant the application permission to access their Google Drive account.
     * @return An Intent configured to launch a browser for Google Drive OAuth sign-in.
     */
    fun getSignInIntent(): Intent {
        val authorizationUrl = generateAuthorizationUrl()

        return Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse(authorizationUrl)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /**
     * Generates the authorization URL required for the user to grant the application
     * permission to access their Google Drive account.
     * Sets the approval prompt to "force" to ensure that the user is always prompted to grant access,
     * even if they have previously granted access.
     * @return The authorization URL.
     */
    private fun generateAuthorizationUrl(): String {
        val jsonFactory: GsonFactory = GsonFactory.getDefaultInstance()
        val secrets = loadClientSecrets(jsonFactory)
        val redirectUri = getRedirectUri(secrets)

        val flow = GoogleAuthorizationCodeFlow.Builder(
            NetHttpTransport(),
            jsonFactory,
            secrets,
            listOf(DriveScopes.DRIVE_FILE, DriveScopes.DRIVE_APPDATA),
        ).setAccessType("offline").build()

        return flow.newAuthorizationUrl()
            .setRedirectUri(redirectUri)
            .set("prompt", "consent select_account")
            .build()
    }

    internal suspend fun refreshToken() = withIOContext {
        val refreshToken = syncPreferences.googleDriveRefreshToken().get()

        if (refreshToken == "") {
            throw Exception(context.stringResource(SYMR.strings.google_drive_not_signed_in))
        }

        val jsonFactory: GsonFactory = GsonFactory.getDefaultInstance()
        val secrets = loadClientSecrets(jsonFactory)

        try {
            val credential = withTokenServerFallback { tokenServerUrl ->
                GoogleCredential.Builder()
                    .setJsonFactory(jsonFactory)
                    .setTransport(NetHttpTransport())
                    .setClientSecrets(secrets)
                    .apply { this.tokenServerUrl = GenericUrl(tokenServerUrl) }
                    .build()
                    .apply { this.refreshToken = refreshToken }
                    .also { it.refreshToken() }
            }
            val newAccessToken = credential.accessToken
            // Save the new access token
            syncPreferences.googleDriveAccessToken().set(newAccessToken)
            setupGoogleDriveService(newAccessToken, credential.refreshToken)
        } catch (e: TokenResponseException) {
            val isInvalidGrant = e.details?.error == "invalid_grant" || e.statusCode == 400
            if (isInvalidGrant) {
                // The refresh token is invalid/expired, clear stale credentials so we don't loop
                this@GoogleDriveService.logcat(LogPriority.ERROR, throwable = e) {
                    "Refresh token is invalid or revoked (HTTP ${e.statusCode}), cleared stale credentials."
                }
                syncPreferences.googleDriveAccessToken().set("")
                syncPreferences.googleDriveRefreshToken().set("")
                driveService = null
                throw Exception("Google Drive authorization expired or revoked. Please sign in again in Settings > Data and storage > Sync.", e)
            } else {
                // Token refresh failed; handle this situation
                this@GoogleDriveService.logcat(LogPriority.ERROR) { "Failed to refresh access token ${e.message}" }
                this@GoogleDriveService.logcat(LogPriority.ERROR) { "Google Drive sync will be disabled" }
                throw Exception("Google Drive token refresh failed (${e.statusCode}): ${e.details?.errorDescription ?: e.message}", e)
            }
        } catch (e: IOException) {
            // Token refresh failed; handle this situation
            this@GoogleDriveService.logcat(LogPriority.ERROR, throwable = e) { "Failed to refresh access token" }
            this@GoogleDriveService.logcat(LogPriority.ERROR) { "Google Drive sync will be disabled" }
            throw Exception("Google Drive connection error: ${e.localizedMessage ?: "Network unreachable"}", e)
        }
    }

    /**
     * Sets up the Google Drive service using the provided access token and refresh token.
     * @param accessToken The access token obtained from the SyncPreferences.
     * @param refreshToken The refresh token obtained from the SyncPreferences.
     */
    private fun setupGoogleDriveService(accessToken: String, refreshToken: String) {
        val jsonFactory: GsonFactory = GsonFactory.getDefaultInstance()
        val secrets = loadClientSecrets(jsonFactory)

        val credential = GoogleCredential.Builder()
            .setJsonFactory(jsonFactory)
            .setTransport(NetHttpTransport())
            .setClientSecrets(secrets)
            .build()

        credential.accessToken = accessToken
        credential.refreshToken = refreshToken

        // EaZy Nuvio+ / Chimanew -->
        driveService = Drive.Builder(
            NetHttpTransport(),
            jsonFactory,
            credential,
        ).setApplicationName(context.stringResource(MR.strings.app_name))
            .setHttpRequestInitializer { httpRequest ->
                credential.initialize(httpRequest)
                httpRequest.connectTimeout = 30000 // 30s
                httpRequest.readTimeout = 60000 // 60s
            }
            .build()
        // EaZy Nuvio+ / Chimanew <--
    }

    /**
     * Handles the authorization code returned after the user has granted the application permission to access their
     * Google Drive account.
     * It obtains the access token and refresh token using the authorization code, saves the tokens to the
     * SyncPreferences, sets up the Google Drive service using the obtained tokens, and initializes the service.
     * @param authorizationCode The authorization code obtained from the OAuthCallbackServer.
     * @param activity The current activity.
     * @param onSuccess A callback function to be called on successful authorization.
     * @param onFailure A callback function to be called on authorization failure.
     */
    fun handleAuthorizationCode(
        authorizationCode: String,
        activity: Activity,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit,
    ) {
        try {
            val jsonFactory: GsonFactory = GsonFactory.getDefaultInstance()
            val secrets = loadClientSecrets(jsonFactory)
            val details = secrets.details
            val redirectUri = getRedirectUri(secrets)

            val tokenResponse: GoogleTokenResponse = withTokenServerFallback { tokenServerUrl ->
                GoogleAuthorizationCodeTokenRequest(
                    NetHttpTransport(),
                    jsonFactory,
                    details.clientId,
                    details.clientSecret,
                    authorizationCode,
                    redirectUri,
                ).apply {
                    grantType = "authorization_code"
                    this.tokenServerUrl = GenericUrl(tokenServerUrl)
                }.execute()
            }

            // Save the access token and refresh token
            val accessToken = tokenResponse.accessToken
            val newRefreshToken = tokenResponse.refreshToken
            val currentRefreshToken = syncPreferences.googleDriveRefreshToken().get()
            val effectiveRefreshToken = if (!newRefreshToken.isNullOrBlank()) newRefreshToken else currentRefreshToken

            // Save the tokens to SyncPreferences
            syncPreferences.googleDriveAccessToken().set(accessToken)
            syncPreferences.googleDriveRefreshToken().set(effectiveRefreshToken)

            setupGoogleDriveService(accessToken, effectiveRefreshToken)
            initGoogleDriveService()

            activity.runOnUiThread {
                onSuccess()
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, throwable = e) { "Failed to handle authorization code" }
            activity.runOnUiThread {
                onFailure(e.localizedMessage ?: "Unknown error")
            }
        }
    }

    fun isConfigured(): Boolean {
        return try {
            loadClientSecrets(GsonFactory.getDefaultInstance())
            true
        } catch (_: GoogleDriveConfigurationException) {
            false
        }
    }

    fun isSignedIn(): Boolean {
        return syncPreferences.googleDriveRefreshToken().get().isNotBlank()
    }

    fun signOut() {
        syncPreferences.googleDriveAccessToken().set("")
        syncPreferences.googleDriveRefreshToken().set("")
        driveService = null
    }

    private fun loadClientSecrets(jsonFactory: GsonFactory): GoogleClientSecrets {
        val rawContent = try {
            context.assets.open(CLIENT_SECRETS_FILE).reader().use { it.readText() }
        } catch (e: IOException) {
            throw GoogleDriveConfigurationException(
                "Google Drive client secrets file is missing",
                e,
            )
        }

        if (rawContent.trim().startsWith("GOCSPX-")) {
            throw GoogleDriveConfigurationException(
                "Google Drive secrets contains only client_secret. Please provide the full client_secrets.json file containing both client_id and client_secret.",
            )
        }

        val secrets = try {
            rawContent.reader().use {
                GoogleClientSecrets.load(jsonFactory, it)
            }
        } catch (e: Exception) {
            throw GoogleDriveConfigurationException(
                "Google Drive client secrets file is invalid: ${e.localizedMessage}",
                e,
            )
        }

        if (secrets.details == null) {
            throw GoogleDriveConfigurationException(
                "Google Drive client secrets file is invalid (missing 'installed' or 'web' section)",
            )
        }

        return secrets
    }

    private inline fun <T> withTokenServerFallback(block: (String) -> T): T {
        return try {
            block(TOKEN_SERVER_URL)
        } catch (e: IOException) {
            if (e is TokenResponseException) throw e
            logcat(LogPriority.WARN, throwable = e) {
                "Token request to $TOKEN_SERVER_URL failed, retrying with $FALLBACK_TOKEN_SERVER_URL"
            }
            block(FALLBACK_TOKEN_SERVER_URL)
        }
    }
}

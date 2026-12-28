# Google Drive Cloud Sync - Future Feature

## Overview
Add manual cloud backup/restore for settings using Google Drive's hidden App Data folder. User triggers sync via buttons in Settings screen.

## User Choices
- **Provider**: Google Drive App Data folder
- **Security**: Store settings as-is (no encryption)
- **Sync timing**: Manual only

---

## Phase 1: Dependencies

### `gradle/libs.versions.toml`
Add versions:
```toml
playServicesAuth = "21.2.0"
credentials = "1.3.0"
googleApiClient = "1.33.0"
googleApiServicesDrive = "v3-rev20231128-2.0.0"
googleIdIdentity = "1.1.1"
```

Add libraries:
```toml
play-services-auth = { group = "com.google.android.gms", name = "play-services-auth", version.ref = "playServicesAuth" }
credentials = { group = "androidx.credentials", name = "credentials", version.ref = "credentials" }
credentials-play-services-auth = { group = "androidx.credentials", name = "credentials-play-services-auth", version.ref = "credentials" }
google-api-client = { group = "com.google.api-client", name = "google-api-client-android", version.ref = "googleApiClient" }
google-api-services-drive = { group = "com.google.apis", name = "google-api-services-drive", version.ref = "googleApiServicesDrive" }
google-id-identity = { group = "com.google.android.libraries.identity.googleid", name = "googleid", version.ref = "googleIdIdentity" }
```

### `app/build.gradle.kts`
Add to dependencies block:
```kotlin
implementation(libs.play.services.auth)
implementation(libs.credentials)
implementation(libs.credentials.play.services.auth)
implementation(libs.google.api.client)
implementation(libs.google.api.services.drive)
implementation(libs.google.id.identity)
```

---

## Phase 2: New Files

### 1. `data/remote/auth/GoogleAuthManager.kt`
- Handle Google Sign-In using Credential Manager API
- Methods: `signIn()`, `signOut()`
- Returns `GoogleIdTokenCredential` on success

### 2. `data/remote/drive/DriveServiceProvider.kt`
- Create Google Drive service instance
- Uses `DriveScopes.DRIVE_APPDATA` (hidden app folder)
- Method: `getDriveService(): Drive?`

### 3. `data/repository/CloudSyncRepository.kt` (interface)
```kotlin
interface CloudSyncRepository {
    val syncState: Flow<CloudSyncState>
    suspend fun signIn(): Resource<Unit>
    suspend fun signOut(): Resource<Unit>
    suspend fun uploadBackup(settingsJson: String): Resource<Unit>
    suspend fun downloadBackup(): Resource<String>
    suspend fun getBackupInfo(): Resource<CloudBackupInfo?>
}
```

### 4. `data/repository/CloudSyncRepositoryImpl.kt`
- Implement interface using GoogleAuthManager and DriveServiceProvider
- File name: `mediamanager_settings_backup.json`
- Store in `appDataFolder` space

### 5. `di/GoogleDriveModule.kt`
- Bind `CloudSyncRepositoryImpl` to `CloudSyncRepository`

---

## Phase 3: Modify Existing Files

### 1. `ui/screens/settings/SettingsUiState.kt`
Add fields:
```kotlin
val isCloudSignedIn: Boolean = false,
val cloudUserEmail: String? = null,
val cloudUserDisplayName: String? = null,
val isCloudSyncing: Boolean = false,
val cloudBackupInfo: CloudBackupInfo? = null,
val cloudSyncMessage: BackupRestoreMessage? = null
```

### 2. `ui/screens/settings/SettingsViewModel.kt`
- Inject `CloudSyncRepository`
- Add: `observeCloudSyncState()`, `signInToCloud()`, `signOutFromCloud()`, `backupToCloud()`, `restoreFromCloud()`, `clearCloudSyncMessage()`

### 3. `ui/screens/settings/SettingsScreen.kt`
Add "Cloud Sync" section after "Data" section:
- If signed out: "Sign in with Google" button
- If signed in: Account info, "Backup to Cloud", "Restore from Cloud" buttons
- Show last backup date when available

---

## Files Summary

| Action | File |
|--------|------|
| Modify | `gradle/libs.versions.toml` |
| Modify | `app/build.gradle.kts` |
| Create | `data/remote/auth/GoogleAuthManager.kt` |
| Create | `data/remote/drive/DriveServiceProvider.kt` |
| Create | `data/repository/CloudSyncRepository.kt` |
| Create | `data/repository/CloudSyncRepositoryImpl.kt` |
| Create | `di/GoogleDriveModule.kt` |
| Modify | `ui/screens/settings/SettingsUiState.kt` |
| Modify | `ui/screens/settings/SettingsViewModel.kt` |
| Modify | `ui/screens/settings/SettingsScreen.kt` |

---

## Pre-requisites (Before Implementation)
1. Create project in Google Cloud Console
2. Enable Google Drive API
3. Configure OAuth consent screen
4. Create OAuth 2.0 Client ID (Android type) with app's SHA-1 fingerprint
5. Note the Web Client ID for `GoogleAuthManager`

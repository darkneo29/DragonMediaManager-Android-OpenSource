# Optional Android push relay

The standard Android build supports local test notifications and scheduled Operations alerts. Remote push is optional. This relay receives Radarr and Sonarr webhook requests and forwards a small data message to one registered Android installation using Firebase Cloud Messaging (FCM). The iOS APNs relay runs independently.

## Set up a private relay

1. Use the [Firebase Android setup guide](https://firebase.google.com/docs/android/setup) to register `com.example.mediamanager` in your own Firebase project. Put its Android configuration at `app/google-services.json` in the Android project. This file is ignored by Git.
2. Configure the matching Firebase project for [Admin SDK messaging](https://firebase.google.com/docs/cloud-messaging/send/admin-sdk). The relay uses Application Default Credentials. Prefer a workload identity when available. If using a service account file, store it outside the checkout, limit file access to the service user, and set `GOOGLE_APPLICATION_CREDENTIALS` to its path. Never package that file with the app.
3. Use Node 24.12 or later. From this directory, run `npm ci` and `npm test`. Tests run locally with an in-memory registration store and a fake sender.
4. Supply `DRAGON_PAIRING_CODE` through the service manager or a private environment file. Use a random value of at least 24 characters. Set `DRAGON_DEVICE_DIR` to a private persistent directory for device tokens. The default is `./registrations`. Keep this directory out of any public document root.
5. Start with `npm start`. The process listens on loopback port 8787 unless `PORT` is set. Put an HTTPS reverse proxy in front of it. Forward `PUT /device`, `DELETE /device`, and `POST /webhook` without redirects. Preserve Authorization and X-Dragon-Pair headers. Limit request rates and disable request-body and credential logging. If using a base path, strip that prefix before forwarding.
6. Build from the Android repository root. Replace the example URL with the HTTPS base reachable from your Android device and servers.

```sh
./gradlew -PdragonPushRelay=https://relay.example.org :app:assembleDebug
```

Omitting the Gradle property disables the Firebase initialization provider and the app's messaging service. A relay build requires a matching Android configuration. Use a device with Google Play services for [FCM client delivery](https://firebase.google.com/docs/cloud-messaging/android/get-started).

## Pair and test

1. Open **Settings → Alerts → Notifications**. Send a device test and allow notifications. Check the Operations activity and warnings channels if notifications are blocked.
2. Enter the relay pairing code and select **Enable push**. This registers a per-installation secret and an FCM token. The app stores the secret encrypted, separately from exported media settings.
3. Copy the webhook URL and password from the app. In each server's **Settings → Connect → Webhook**, use POST and Basic authentication with username `dragon` and that password. Select only the events you want. Test and save. Each Android installation requires its own webhook entry.
4. **Test relay** requests a real push. Verify it appears and opens download activity. An accepted relay request alone does not confirm end-to-end delivery.
5. To disconnect, disable push in the app and remove the server webhook. Local receipt stops immediately. If the network is unavailable, Android schedules retries and the Notifications dialog allows manual removal. A lost device or uninstalled app may require removal of its token on the relay.

## Data flow and limits

The relay sees the original webhook body, which may include personal library details, server paths and filenames. It stores only the FCM token under a derived registration identifier. Forwarded data consists of that identifier, the service label and the event type. The phone builds the displayed message locally. Pairing, registration and webhook credentials are separate. Rotating the pairing code prevents pairing with the old code and leaves existing registrations in place.

| Events | Destination |
| --- | --- |
| Test, Grab, DownloadFailed, ManualInteractionRequired | Downloads → Activity → Queue |
| Download, Import | Downloads → Activity → History |
| Health, HealthRestored | Operations |

Other event types are ignored. Device push and scheduled alerts are independent, so both can report the same issue. Push uses Android channel preferences and does not apply the scheduled worker's quiet hours. Delivery depends on the relay, network, Google services, Android permissions and [FCM message handling](https://firebase.google.com/docs/cloud-messaging/android/receive-messages). The relay sets a one-hour delivery lifetime. There is no durable message queue or delivery guarantee.

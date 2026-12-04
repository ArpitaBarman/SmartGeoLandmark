# SmartGeoLandmarks explanation guide

Use this file to understand and explain the generated project.

## 1. Why two modules?

`app` is the real Android application. It owns Android-specific APIs: Compose,
Room, WorkManager, Fused Location, Photo Picker, DataStore, and osmdroid.

`shared` is the KMP library. It owns API DTOs and the Ktor client. It has an
Android target using Ktor OkHttp and a JVM target using Ktor CIO. This is why the
project is genuinely Kotlin Multiplatform even though the assessed application
is Android.

## 2. API call path

`MainViewModel -> LandmarksRepository -> SmartLandmarksApi -> faculty api.php`

`SmartLandmarksApi` adds both `action=...` and `key=...` to each request. It
throws `ApiException` for non-2xx responses so the ViewModel can surface a
human-readable Snackbar.

## 3. Why Room is the source of truth

Compose never depends directly on a successful HTTP response. It observes Room
Flows. A network refresh writes to Room; the UI updates because Room emits a new
Flow value. If the network disappears, the last successful database content is
still available.

## 4. Exact visit flow

1. User taps Visit.
2. Compose requests location permission if needed.
3. `MainViewModel` gets current GPS coordinates.
4. `LandmarksRepository.queueVisit()` inserts a Room `VisitEntity` with status
   `QUEUED`.
5. A unique `VisitSyncWorker` is enqueued with a CONNECTED network constraint.
6. Worker sends `visit_landmark` only when network is available.
7. Server returns `job_id`; Room status becomes `PENDING`.
8. Worker polls `get_job_status` every 2 seconds inside `CoroutineWorker`.
9. `done` -> distance is saved, status becomes `DONE`, and landmarks refresh so
   any changed score/visit_count is visible.
10. `failed` -> status becomes `FAILED` with error text.
11. Temporary network/server problems -> WorkManager `Result.retry()` with
    exponential backoff.

The UI thread never loops or sleeps.

## 5. Offline visit flow

The same steps are used. The difference is that the WorkManager network
constraint prevents execution until connectivity returns. The request is
already safely stored in Room, so closing/restarting the app does not lose it.

## 6. Multipart upload

The API's create endpoint requires `multipart/form-data`. `AddViewScreen` uses
Android Photo Picker, validates JPEG/PNG/WebP and <= 2 MB, reads bytes through
ContentResolver, and passes an `UploadImage` to shared KMP code. Ktor sends
`title`, `lat`, `lon`, and binary `image` as multipart fields.

## 7. Map marker score colors

The Map screen computes the minimum and maximum score of the current landmark
set. Each landmark is normalized between them. Hue is then mapped from red
(low) through yellow (middle) to green (high). This avoids assuming the server
score is always in a fixed 0–100 range.

## 8. Soft delete and restore

Delete uses the API's form-urlencoded `id` field. On success the active Room row
is removed immediately. Because deleted rows do not come back from
`get_landmarks`, restore is provided by manually entering the known landmark ID
on Add/View. Restore calls the API then refreshes Room.

## 9. Theme

DataStore stores one boolean, `dark_mode`. The top-right sun/moon icon toggles
it. The preference survives process death and device restart.

## 10. Most important files

- `shared/.../SmartLandmarksApi.kt`: every REST operation and HTTP error handling.
- `data/LandmarksRepository.kt`: network/cache coordination + visit pipeline.
- `background/VisitSyncWorker.kt`: reliable background execution.
- `data/AppDatabase.kt`, DAOs, entities: offline data and visit history.
- `MainViewModel.kt`: UI-facing operations and state.
- `ui/MapScreen.kt`: OSM and score-colored markers.
- `ui/LandmarksScreen.kt`: list, sort, filter, visit, delete.
- `ui/ActivityScreen.kt`: visit history and distances.
- `ui/AddViewScreen.kt`: GPS, image picker, create, delete, restore.

SmartLandmarksKMP
=================

Project Overview
----------------
SmartLandmarksKMP is a Kotlin Multiplatform (KMP) Android application for the
CSE 489 Smart Geo-Tagged Landmarks task. The Android app uses Jetpack Compose
and OpenStreetMap/osmdroid. Shared KMP code contains the Ktor-based API client
and serializable network models. The shared module has Android and JVM targets.

The app uses the faculty production backend only:
https://labs.anontech.info/cse489/exm3/api.php

The project is configured for student ID 24341212 in gradle.properties. The
app sends STUDENT_ID as the key on every API request unless STUDENT_KEY is
set to a separate faculty-issued key. The Android package includes the student
ID so cached landmarks and queued visits stay with their own installation.

Features Implemented
--------------------
1. Bottom Navigation with four tabs: Map, Landmarks, Activity, Add/View.
2. OpenStreetMap map centered on Bangladesh.
3. One map marker per active landmark.
4. Marker color is normalized from low score (red) through yellow to high score
   (green), based on the currently loaded server scores.
5. Marker click displays landmark details using osmdroid's info window.
6. Landmark list displays title, image, score, GPS position, visit count, and
   average distance.
7. Sorting by score and filtering by minimum score.
8. GPS-based Visit action using Fused Location Provider.
9. Visit requests are persisted locally before network submission.
10. WorkManager sends queued visits, stores returned job_id, and polls
    get_job_status in the background until done/failed.
11. WorkManager is network-constrained and uses retry/backoff, so offline visits
    are queued and resumed when connectivity returns.
12. Room local cache for landmarks and visit history.
13. Offline landmark display from Room when refresh cannot reach the API.
14. Activity/Visit History screen with landmark name, local visit time, status,
    GPS coordinates, and returned distance.
15. Add Landmark form with title, latitude, longitude, GPS auto-fill, Android
    Photo Picker, client-side image type validation, and 2 MB size validation.
16. create_landmark uses multipart/form-data exactly as required by the API.
17. Soft Delete and Restore using application/x-www-form-urlencoded.
18. Snackbar success/error feedback and graceful network/API error handling.
19. Persistent clean light/dark (night) mode using DataStore.
20. KMP shared module with Ktor client and Android/JVM platform HTTP engines.

API Usage
---------
Every endpoint is the same physical api.php script with an action query
parameter plus the student key.

- GET  action=get_landmarks
  Caches active landmarks in Room after a successful response.

- POST action=visit_landmark
  JSON body:
  landmark_id, user_lat, user_lon
  Returns job_id + status=pending. The UI does not assume that distance exists
  in this response.

- GET action=get_job_status&job_id=<id>
  WorkManager polls this endpoint. pending is polled again; done stores the
  returned distance; failed stores the error.

- POST action=create_landmark
  multipart/form-data fields: title, lat, lon, image.
  The image is JPEG/PNG/WebP and limited to 2 MB by the API.

- POST action=delete_landmark
  application/x-www-form-urlencoded field: id.

- POST action=restore_landmark
  application/x-www-form-urlencoded field: id.

Offline Strategy
----------------
Room is the single source of truth for the UI. A successful get_landmarks call
replaces the active landmark cache. If networking fails, the previous Room
cache remains and the user can still browse it.

A Visit is always inserted into Room first with status QUEUED. A unique
WorkManager request is then scheduled with NetworkType.CONNECTED. This means
online and offline visits follow the same reliable pipeline. When the worker
runs it submits visit_landmark, stores the job_id as PENDING, polls
get_job_status in a CoroutineWorker without blocking the UI thread, and writes
DONE/distance or FAILED/error back to Room. If networking fails or a job stays
pending for longer than one worker run, WorkManager retries with exponential
backoff. Pending visits are re-enqueued when the app starts as an extra safety
measure.

Architecture Used
-----------------
UI (Jetpack Compose)
        |
MainViewModel
        |
LandmarksRepository
   |             |
 Room          Ktor API (shared KMP)
   ^             |
   |         Faculty REST API
WorkManager

Additional Android services:
- Fused Location Provider for current GPS coordinates.
- DataStore for persistent dark/light preference.
- Photo Picker + ContentResolver for image selection/upload.
- osmdroid for OpenStreetMap.

The shared KMP module contains DTOs, API exception handling, multipart/form
handling, and the API client. Android-only persistence/background/location/UI
remain in the Android app module because Room, WorkManager, Fused Location, and
osmdroid are Android-specific requirements.

Challenges Faced
----------------
1. The visit endpoint is asynchronous. The initial POST only creates a job, so
   the job_id must be persisted and polled later rather than blocking the UI.
2. Offline visits must survive app restarts and unreliable connectivity. Room +
   WorkManager solves both offline queueing and pending-job recovery.
3. create_landmark cannot send raw JSON because the backend reads PHP $_FILES;
   it must use multipart/form-data.
4. Soft-deleted landmarks disappear from get_landmarks, so restore requires a
   known landmark ID. The Add/View screen therefore includes manual Delete /
   Restore by ID controls.
5. Server scores are dynamic and may differ per student key, so the app does not
   reproduce the score formula. It displays the server-provided score and maps
   marker colors relative to currently loaded scores.

Build / Run
-----------
Recommended environment used for this project:
- Android Studio Quail 3 (2026.1.3)
- Android Gradle Plugin 9.3.0
- Gradle 9.5.0
- JDK 25 for Gradle (available in the bundled Android Studio runtime)
- compileSdk 37
- targetSdk 37
- minSdk 26
- Kotlin 2.3.20
- Compose BOM 2026.08.00

1. Install Android SDK Platform 37 in Android Studio's SDK Manager.
2. Open the SmartLandmarksKMP root folder in Android Studio.
3. Allow Gradle sync to download dependencies.
4. Run the app on an Android device/emulator with Google Play Services for
   Fused Location.
5. Grant location permission when using Visit or Use current GPS.
6. Open Landmarks. If the API returns HTTP 403 invalid_or_expired_key and the
   faculty has issued a separate key, set STUDENT_KEY in gradle.properties and
   rebuild the app.

Important Offline Exam Preparation
----------------------------------
Before going into an internet-free exam environment, while internet is still
available:

1. Open and sync this project once.
2. Install Android SDK Platform 37 and required build tools.
3. Run: ./gradlew assembleDebug
4. Run the app once on the intended device/emulator.
5. In Android Studio enable Gradle Offline Mode and run assembleDebug again to
   verify every Gradle/Maven dependency is cached locally.

OpenStreetMap map tiles themselves normally require network unless already in
osmdroid's tile cache. The assignment's offline requirement is implemented for
landmark data and visit request synchronization; a completely uncached map tile
area cannot be downloaded without internet.

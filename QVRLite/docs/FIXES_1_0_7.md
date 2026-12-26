# QVRLite 1.0.7-beta1 (versionCode 8)

Fixes clips lost on Android 10 when a recording reached its limit.

- Cause: the app gave the time and size limits to Android's MediaRecorder. On Android 10, the media
  service can crash when the recorder stops itself at a limit. The clip was left without its index, so
  it could not be played, and repeat and dash cam recording ended there.
- QVRLite now ends each clip itself (`RecordingService.limits`, `CapturePolicy.clipTimeLeft` and
  `CapturePolicy.clipTarget`). The recorder has no time limit any more, and its own size limit is at
  least 100 MB past the chosen one, so it is only a backstop.
- The maximum file size works the same way. Clips still end at 95% of the size, as before.
- With no size limit set, a clip still ends at 3.8 GB so that it fits a 4 GB file, and QVRLite now ends
  that one itself too.
- Paused time does not count towards a time limit, as before.
- If a clip still can't be finished, its file is kept, the final message says so, and repeat and dash
  cam recording carry on with the next clip. After three in a row the recording ends.
- Permissions, on-screen text, settings and the manifest are unchanged apart from the version.

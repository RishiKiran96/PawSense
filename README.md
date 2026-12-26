# PawSense — Accessible Pet Companion

Formerly **Bonnielyser**. Existing internal IDs and storage keys are retained where necessary for compatibility.

**Purpose:** an open-source assistive Android application for blind and low-vision pet owners. It aims to make everyday interactions with a pet easier through accessible, spoken descriptions of observable cues and cautious, personalized pattern matching.

**Stage:** accessibility source preview, not a validated assistive or clinical device. The current implementation analyses imported video clips, not a live camera. It estimates overall frame movement and potential sound tags, and experimentally compares clips with personally confirmed toilet outcomes. It does not yet identify specific pet actions, locate the animal, identify hazards or reliably predict behaviour. Do not use it for navigation, hazard detection, diagnosis, emergencies or as a substitute for care.

## Accessibility preview

- Read or speak an analysis summary; optional automatic speech is off by default to protect privacy.
- An installed non-network English Android TTS voice is selected if available; otherwise the text remains available to a screen reader.
- Clear result text separates observed visual/audio cues from uncertain pattern matches.
- Larger labelled action buttons and existing screen-reader labels; TalkBack and large-text usability require physical-device testing.
- Labels can be confirmed by a trusted helper. Leave uncertain outcomes unlabelled.

No user recordings, personal datasets, signing keys or model binaries are published. See [Accessibility and evaluation](ACCESSIBILITY.md), [roadmap](ROADMAP.md), and [contributing](CONTRIBUTING.md).

## Use

1. Build a new APK on Android 12 or newer using the instructions below. The previous signed 1.0 APK does not include this accessibility preview. The source targets Android 12+ with arm64 and emulator compatibility. The APK also supports x86-64 for emulators. Android may request permission for the app you open the APK from to install an APK. No camera, microphone, storage-wide, or network permission is needed inside PawSense.
2. In **Analyse**, choose an existing 5–15-second clip from the Android picker. For best results trim longer footage in Gallery first; the app reads at most the first 15 seconds and accepts files up to 256 MiB. Keep your pet visible if possible; the app cannot confirm framing. If the clip isn’t on-device yet, choose an on-device copy for a fully offline flow.
3. Record what actually happened within roughly two minutes after the clip: **Peed**, **Pooped**, or **Neither**. Mark **Both** if both occurred; that outcome is logged but not used to train single-outcome classification. If you didn’t observe what happened or the clip already shows the act, don’t label it. Don’t postpone a toilet break to collect footage. Use different episodes, not edits or duplicate clips from one episode. Match room, camera angle, time of day, and background audio across outcome groups when possible to avoid teaching environmental shortcuts.
4. Before selecting a just-recorded clip, optionally log meals and toilet events, then enable **Use these logs for my next clip**. Don’t use that switch for older clips. Context is taken at selection time and is a small input only if comparable times are known. Logs don’t diagnose urgency.
5. **History** shows results recorded before you gave the label, per-outcome correct/tested counts, and how often the model made a prediction instead of abstaining. It cannot retroactively rescore past uncertain clips as successful predictions. No labeled puppy clips are included, and the accuracy screen starts blank.
6. **Data**: Export a JSON backup (trained examples, features, results and logs) or a CSV summary. Backups merge without overwriting duplicates. Both omit original video/audio. Save to a local folder rather than a cloud document provider if you want to keep the exports local. Raw clips stay in Gallery and are not retained by the app. Do not publicly share backups unless you intend to share the timestamps and learned features.

## Model design and limitations

- **MediaPipe MobileNet V3 Small** takes 224×224 RGB normalized to [0,1], returning a 1024-dimensional image embedding. We take up to 12 timed samples, average their normalized embeddings, and compute simple adjacent-frame luminance change. Movements describe the entire frame, not just the puppy. This is not dog pose tracking. The app does not report a sniff/squat/circle unless real support for those labels is added in a future build.
- **TensorFlow YAMNet Lite** takes 15,600 waveform samples, mono at 16 kHz. The Android decoder takes PCM from the clip, mixes channels, resamples, and averages 521 event scores over windows. Quiet or unusable audio is omitted. Listed sound cues are model tags, may be background noise, and do not reveal intent. The two weights total **8,244,480 bytes (~8.24 MB)**.
- **Personal model**: class-balanced nearest-neighbor voting on feature distances. At least five confirmed, distinct-file examples of each class, plus both a similarity threshold and a nearest-class margin, are required to return a likely outcome. Confidence thresholds are conservative engineering defaults, not calibrated probabilities. Video contributes the most, audio and optional context less. Exact duplicate bytes are rejected, but this cannot detect every edited copy of the same event.
- **Why not MoViNet?** Its published checkpoints are based on human-action datasets such as Kinetics. Neither it nor MobileNet/YAMNet has a reliable label for a pre-elimination signal. MobileNet + YAMNet uses a small bundle and exposes inspectable features; Pet-specific learning comes only from observed outcomes.
- **Validation**: Do not infer sensitivity or real-world accuracy from fixture tests. Discard classes that correlate mostly with the room or handler. Evaluate on later, separate episodes, keep track of coverage, and compare with a simple rule based on time since last break. Best-case numbers on a few clips do not validate the method. Behaviour and surroundings may change over time.
- Data remains in Android app-private storage unless exported. The app has no INTERNET permission or telemetry and disables Android automatic backup. Temporary file copies are removed after each analysis and stale ones are cleared on launch. A power loss can interrupt cleanup until next open. Up to 250 clip records and 400 events may be stored; remove older entries after backup when full.

## Build

Linux shell with Android SDK Platform 35, Build Tools 35.0.0, JDK 17+ with javac, curl, zip/unzip and sha256sum. Point `ANDROID_SDK_ROOT` to that SDK. Alternatively set `ANDROID_JAR` and `BUILD_TOOLS` explicitly. For a reproducible personal build:

```sh
./build.sh
```

The build uses pinned Google Maven LiteRT 1.4.1 AARs and verifies SHA-256 hashes of the third-party files. ML weights are not committed; fetch.sh retrieves the pinned upstream assets and checks SHA-256 before building. For Linux builders without javac, ECJ 3.42 with `ECJ_JAR` is an optional fallback. Generated APK: `out/PawSense.apk`.

The APK is signed with a local project key. The private key is omitted from this source bundle; a fresh self-build creates a different signature and cannot overwrite the delivered APK. Export a JSON backup before switching signers.

## Tests

- `tests/PetSummaryTest.java`: checks cautious spoken-summary wording, abstention and motion categories. Newly added; execution requires a JDK.

- `tests/LearnerTest.java`: host tests on explicitly artificial feature vectors; tests abstention, ranking and timing weights, not predictive ability.
- `tests/models_smoke.py`: runs both bundled models via CPU LiteRT on real encoded media using ffmpeg (check the synthetic fixture generator below; it is not a real pet dataset). Install `ai-edge-litert` and `numpy` into a test venv.
- `tests/build-device-test.sh`: creates a signed instrumentation APK and, if needed, a four-second synthetic H.264/AAC clip with ffmpeg. On a development device or emulator install both APKs and run `adb shell am instrument -w io.bonnielyser.test/io.bonnielyser.DeviceTest`. The test covers Android media decoding, both models, saving a confirmed label and optional meal, and deduplicating a local backup.
- `TEST-RESULTS.md` lists checks actually performed for the delivered build.

## Primary references and licenses

- MediaPipe image embedder: https://ai.google.dev/edge/mediapipe/solutions/vision/image_embedder — model asset has Apache-2.0 metadata.
- YAMNet: https://github.com/tensorflow/models/tree/master/research/audioset/yamnet — model and bundled sound class list are distributed under Apache-2.0.
- LiteRT: https://github.com/google-ai-edge/LiteRT — runtime license and third-party terms bundled in `assets/LiteRT-LICENSE.txt`.
- MoViNet context: https://blog.tensorflow.org/2022/04/video-classification-on-edge-devices.html
- Housetraining context: https://vcahospitals.com/know-your-pet/house-training-your-puppy

## License

MIT for original project code; third-party dependencies and assets retain their own terms (see THIRD_PARTY.md).

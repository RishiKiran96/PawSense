# Historical 1.0 build verification — not the accessibility preview

The following results concern the original December 2026 APK. The newly changed accessibility source has not been compiled, installed, or evaluated with TalkBack.


- APK compiled for Android 12+ (API 31 minimum, API 35 target) with arm64-v8a and x86-64. Native LiteRT segment alignment verified at 16 KiB for both architectures. The manifest declares no permissions. APK zip alignment and v3 signature verified.
- APK SHA-256: `2ba0da2c3444845f995fb0f9894d8c60a0c67a359002a44ee8706bf3c2cb3562`.
- Classifier JVM tests passed: cold start abstains, all three labels are reachable, ambiguous and distant features abstain, missing data works, and optional context cannot dominate the feature distance.
- Dataset JVM tests passed: results persist through JSON round-trip, counted predictions exclude uncertain cases, labels feed only intended classes, optional context excludes future events, and malformed imports fail without replacing the data. Host AtomicFile is a test stand-in.
- Both bundled model files executed using CPU LiteRT on an encoded H.264/AAC fixture; output dimensions 1024 and 521, with finite nonzero feature vectors. Checked normalization against original model metadata.
- This release has not been tested on Bonnie or on a physical Nothing Phone (4a) Pro. No predictive accuracy for Bonnie has been demonstrated.
- The delivered signed APK installed on the x86-64 Android 12 emulator.
- Full Android smoke test was inconclusive: the software-only emulator’s System UI stopped responding. Package installation succeeded, but the in-app picker-to-result flow and on-device instrumentation are not verified.

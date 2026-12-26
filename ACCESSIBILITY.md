# Accessibility and evaluation plan

## Intended audience and boundary

Blind and low-vision pet owners who want supplementary information about their pets. The prototype does not provide mobility or hazard guidance, verify a pet's location, diagnose an animal or anticipate every action. It is an assistive technology research project, not a substitute for a person, guide dog or professional care.

## Current source preview

Imported short videos only. The app describes aggregate frame movement and possible YAMNet audio classifications, which can be caused by other objects, people and background noise. Experimental matches reflect past user-confirmed toileting outcomes rather than reliable predictions. Speech uses an installed non-network Android TTS voice if available; speech is user-triggered or explicitly enabled, with a stop control. If no voice is available, the result remains screen-readable.

## Proposed roadmap

1. Co-design with blind and low-vision pet owners; document obstacles in recording, orientation, focus order and labelling.
2. Test TalkBack, keyboard/switch access, text scaling, contrast, touch target sizes, and speech interruption on supported Android devices.
3. Add a consent-based, opt-in live camera mode after safe framing feedback and battery/latency evaluations. No continuous background recording by default.
4. Explore validated pet-specific detection/tracking and activity labels such as resting, moving, playing or drinking. Evaluate against human annotations from distinct episodes and animals; report failure modes and coverage.
5. Study individualized behaviour forecasting independently from action recognition. Compare with simple baselines; refuse low-confidence or out-of-distribution results. Do not represent probabilities as calibrated without evidence.
6. Optional privacy-preserving notification and haptic cue design only after usability evaluation.

## Validation

Measure task completion with screen readers and large text, spoken-result latency, false or misleading descriptions, correct abstention and independent episode-level accuracy, plus user-reported usefulness. Use synthetic or appropriately consented pet recordings, avoid uploading identifiable people or home scenes, and publish results including failures. Do not assert clinical efficacy or accessibility compliance until independently evaluated.

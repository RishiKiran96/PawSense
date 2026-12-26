package io.bonnielyser;

/** Describes measured cues separately from a tentative, personalized pattern match. */
final class PetSummary {
    static String describe(float motion, String audioNote, int guess) {
        String movement;
        if (!Float.isFinite(motion) || motion < 0) movement = "Overall movement could not be estimated.";
        else movement = (motion < .035f ? "Low" : motion < .11f ? "Moderate" : "High")
                + " overall movement in the clip. This may include camera or background movement.";
        String audio = audioNote == null || audioNote.trim().isEmpty()
                ? "No usable sound description." : audioNote;
        String prediction;
        switch (guess) {
            case 0: prediction = "Experimental match: similar to clips followed by peeing."; break;
            case 1: prediction = "Experimental match: similar to clips followed by pooping."; break;
            case 2: prediction = "Experimental match: similar to clips followed by neither."; break;
            default: prediction = "Uncertain. There is no reliable pattern match."; break;
        }
        return movement + " " + audio + " " + prediction +
                " This is not a confirmed pet action or a safety alert. Do not rely on it to navigate or decide when to care for your pet.";
    }

    private PetSummary() {}
}

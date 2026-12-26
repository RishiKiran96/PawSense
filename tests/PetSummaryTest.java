package io.bonnielyser;

public class PetSummaryTest {
    static void check(boolean condition, String failure) {
        if (!condition) throw new AssertionError(failure);
    }
    public static void main(String[] args) {
        String unknown = PetSummary.describe(.01f,null,-1);
        check(unknown.contains("Low overall movement") && unknown.contains("Uncertain"), "low motion and abstention");
        check(unknown.contains("not a confirmed pet action"), "safety boundary");
        String predicted = PetSummary.describe(.2f,"Possible sounds: bark. They may be background sounds.",0);
        check(predicted.contains("High overall movement") && predicted.contains("background sounds"), "observations retained");
        check(predicted.contains("Experimental match: similar to clips followed by peeing"), "careful prediction");
        check(PetSummary.describe(Float.NaN,"",3).contains("could not be estimated"), "invalid motion");
        System.out.println("PASS: descriptive cues, uncertainty and limitations");
    }
}

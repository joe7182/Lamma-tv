package tv.lamma.core;

/**
 * The decision wheel: the names of the people in the room go round, and one of them gets the job.
 * The questions are the ones a family argues about; the wheel only settles them.
 */
public final class Wheel {

    private static final String[] ARABIC = {
            "منو يسوّي الچاي؟",
            "منو يغسل المواعين؟",
            "منو يختار الفيلم؟",
            "منو يبدي أول؟",
            "منو يجيب العشا؟",
            "منو ياخذ العيدية الكبيرة؟",
            "منو يرتّب القعدة؟",
    };
    private static final String[] ENGLISH = {
            "Who makes the tea?",
            "Who washes the dishes?",
            "Who picks the film?",
            "Who goes first?",
            "Who fetches dinner?",
            "Who gets the big Eid gift?",
            "Who tidies up?",
    };

    private Wheel() {
    }

    public static int count() {
        return ARABIC.length;
    }

    public static String question(int index, boolean arabic) {
        String[] list = arabic ? ARABIC : ENGLISH;
        return list[Math.floorMod(index, list.length)];
    }
}

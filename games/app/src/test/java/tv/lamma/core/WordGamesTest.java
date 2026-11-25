package tv.lamma.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class WordGamesTest {

    private static String asset(String name) throws Exception {
        File file = new File("src/main/assets/lamma/" + name);
        if (!file.exists()) file = new File("app/src/main/assets/lamma/" + name);
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private static List<String> words(int n) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add("w" + i);
        return out;
    }

    // ---- The lists that ship with the app ----------------------------------------------------------

    @Test
    public void theWordListHasItsSectionsAndNoRepeats() throws Exception {
        Map<String, List<String>> words = Content.words(asset("words-ar.txt"));
        assertTrue(words.containsKey("أفلام مصرية"));
        assertTrue(words.containsKey("مسرحيات مصرية"));
        assertTrue(words.containsKey("للأطفال"));
        assertTrue(words.get("أفلام مصرية").contains("الناظر"));
        assertTrue(words.get("مسرحيات مصرية").contains("مدرسة المشاغبين"));
        for (Map.Entry<String, List<String>> section : words.entrySet()) {
            assertTrue(section.getKey() + " is too short", section.getValue().size() >= 20);
            assertEquals(section.getKey(), section.getValue().size(), new HashSet<>(section.getValue()).size());
            for (String w : section.getValue()) {
                assertFalse("a note read as a word: " + w, w.startsWith("#") || w.startsWith("["));
                assertTrue("too long to act: " + w, w.length() <= 40);
            }
        }
    }

    @Test
    public void everyProverbHasAStartAnEndingAndAMeaning() throws Exception {
        List<ProverbQuiz.Proverb> proverbs = Content.proverbs(asset("proverbs-ar.txt"));
        assertTrue(proverbs.size() >= 60);
        Set<String> starts = new HashSet<>(), regions = new HashSet<>();
        for (ProverbQuiz.Proverb p : proverbs) {
            assertFalse(p.start.isEmpty() || p.end.isEmpty());
            assertFalse("no meaning for: " + p.start, p.meaning.isEmpty());
            assertTrue("the same start twice: " + p.start, starts.add(p.start));
            regions.add(p.region);
        }
        assertEquals(new HashSet<>(Arrays.asList("عربية معروفة", "عراقية", "خليجية")), regions);
    }

    @Test
    public void notesBlankLinesAndQuotesAreLeftOut() {
        Map<String, List<String>> words = Content.words("﻿# note\n\n[a]\r\none\r\n \"two\" \n# x\none\n[b]\nthree\n");
        assertEquals(Arrays.asList("one", "two"), words.get("a"));
        assertEquals(Arrays.asList("three"), words.get("b"));
        List<ProverbQuiz.Proverb> proverbs = Content.proverbs("[r]\nstart | end | means\nno bar here\n | x |\n");
        assertEquals(1, proverbs.size());
        assertEquals("means", proverbs.get(0).meaning);
        assertEquals("r", proverbs.get(0).region);
    }

    // ---- Charades ----------------------------------------------------------------------------------

    @Test
    public void fourPlayersMakeTwoTeamsThatTakeTurnsToAct() {
        Charades c = new Charades(5, words(30), new Random(1));
        assertTrue(c.teams);
        assertEquals(6, c.totalTurns);
        int[] actors = new int[6];
        for (int t = 0; t < 6; t++) {
            actors[t] = c.actor();
            assertEquals(t % 2, c.side());
            assertTrue(c.begin(c.actor(), 0));
            assertTrue(c.tick(Charades.TURN_MILLIS));
            c.next();
        }
        assertEquals("[0, 1, 2, 3, 4, 1]", Arrays.toString(actors));
        assertEquals(Charades.Stage.OVER, c.stage());
    }

    @Test
    public void twoPlayersHaveNoTeamsAndTheActorScores() {
        Charades c = new Charades(2, words(30), new Random(1));
        assertFalse(c.teams);
        assertEquals(4, c.totalTurns);
        assertFalse("only the actor starts the turn", c.begin(1, 0));
        assertTrue(c.begin(0, 0));
        String first = c.word();
        assertFalse(first.isEmpty());
        assertFalse("only the actor may say it was guessed", c.got(1, 1000));
        assertTrue(c.got(0, 1000));
        assertTrue(c.skip(0, 2000));
        assertTrue(c.got(0, 3000));
        assertEquals(2, c.score(0));
        assertEquals(0, c.score(1));
        assertEquals(Arrays.asList(first), c.gotThisTurn().subList(0, 1));
        assertEquals(1, c.skippedThisTurn().size());
        assertEquals(57_000, c.millisLeft(3000));
    }

    @Test
    public void theMinuteEndsTheTurnAndLateAnswersDoNotCount() {
        Charades c = new Charades(2, words(30), new Random(1));
        c.begin(0, 0);
        assertFalse(c.tick(59_999));
        assertFalse("too late", c.got(0, 60_000));
        assertEquals(Charades.Stage.TURN_END, c.stage());
        assertEquals(0, c.score(0));
        assertEquals("the word left on screen was not guessed", 1, c.skippedThisTurn().size());
        assertTrue(c.winners().isEmpty());
        c.next();
        assertEquals(Charades.Stage.READY, c.stage());
        assertEquals(1, c.actor());
        assertEquals("", c.word());
    }

    @Test
    public void aSmallListGoesRoundAgainRatherThanRunningOut() {
        Charades c = new Charades(2, words(3), new Random(1));
        c.begin(0, 0);
        for (int i = 0; i < 10; i++) assertTrue(c.got(0, i));
        assertEquals(10, c.score(0));
        assertFalse(c.word().isEmpty());
    }

    @Test
    public void theHigherScoreWinsAndATieHasTwoWinners() {
        Charades c = new Charades(2, words(30), new Random(1));
        for (int t = 0; t < 4; t++) {
            c.begin(c.actor(), 0);
            c.got(c.actor(), 1);
            c.tick(Charades.TURN_MILLIS);
            c.next();
        }
        assertEquals(Arrays.asList(0, 1), c.winners());
    }

    // ---- The proverb quiz --------------------------------------------------------------------------

    private static List<ProverbQuiz.Proverb> pool(int n) {
        List<ProverbQuiz.Proverb> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(new ProverbQuiz.Proverb("s" + i, "e" + i, "m" + i, "r"));
        return out;
    }

    @Test
    public void everyQuestionOffersTheRightEndingOnceAmongFour() {
        ProverbQuiz q = new ProverbQuiz(1, pool(40), new Random(3), 0);
        assertEquals(10, q.questions());
        for (int i = 0; i < 10; i++) {
            String[] options = q.options();
            assertEquals(4, options.length);
            assertEquals(4, new HashSet<>(Arrays.asList(options)).size());
            assertEquals(q.proverb().end, options[q.rightOption()]);
            q.answer(0, q.rightOption(), 0);
            q.next(0);
        }
        assertEquals(ProverbQuiz.Stage.OVER, q.stage());
    }

    @Test
    public void aFastRightAnswerScoresMoreThanASlowOneAndAWrongOneNothing() {
        ProverbQuiz q = new ProverbQuiz(3, pool(20), new Random(3), 1000);
        int right = q.rightOption(), wrong = (right + 1) % 4;
        assertTrue(q.answer(0, right, 1000));
        assertFalse("one answer each", q.answer(0, wrong, 1100));
        assertEquals(ProverbQuiz.Stage.ASKING, q.stage());
        assertTrue(q.answer(1, right, 1000 + 16_000));
        assertTrue(q.answer(2, wrong, 1000 + 17_000));
        assertEquals("everyone answered, so it reveals at once", ProverbQuiz.Stage.REVEAL, q.stage());
        assertEquals(15, q.score(0));
        assertEquals(11, q.score(1));
        assertEquals(0, q.score(2));
        assertEquals(15, q.gainedBy(0));
    }

    @Test
    public void timeRunningOutRevealsAndSilenceScoresNothing() {
        ProverbQuiz q = new ProverbQuiz(2, pool(20), new Random(3), 0);
        q.answer(0, q.rightOption(), 5000);
        assertFalse(q.tick(19_999));
        assertTrue(q.tick(20_000));
        assertEquals(ProverbQuiz.Stage.REVEAL, q.stage());
        assertFalse("too late", q.answer(1, q.rightOption(), 20_001));
        assertEquals(-1, q.answerOf(1));
        assertTrue(q.score(0) > 0);
        q.next(30_000);
        assertEquals(2, q.number());
        assertEquals(-1, q.answerOf(0));
        assertEquals(20_000, q.millisLeft(30_000));
    }

    // ---- In the room -------------------------------------------------------------------------------

    @Test
    public void roomKeepsTheWordFromEveryoneButTheActor() throws Exception {
        GameRoom room = new GameRoom(new Random(6));
        room.setContent(Content.words(asset("words-ar.txt")), Content.proverbs(asset("proverbs-ar.txt")));
        GameRoom.Player a = room.join(room.code(), "علي"), b = room.join(room.code(), "سارة");
        assertNotNull(b);
        while (room.kind() != GameRoom.Kind.CHARADES) room.cycleKind(1);
        assertEquals("", room.categoryName());
        room.option(1);
        assertEquals("أكلات", room.categoryName());
        assertTrue(room.start());
        assertFalse(room.act(b.token, "begin", 0, 0));
        assertTrue(room.act(a.token, "begin", 0, 0));
        String word = room.charades().word();
        assertTrue(Content.words(asset("words-ar.txt")).get("أكلات").contains(word));
        assertTrue(room.phoneJson(a.token).contains("\"word\":\"" + word + "\""));
        assertTrue(room.phoneJson(b.token).contains("\"word\":\"\""));
        assertFalse(room.phoneJson(b.token).contains(word));
        assertTrue(room.act(a.token, "got", 0, 1000));
        room.tick(Charades.TURN_MILLIS);
        assertEquals(GameRoom.Phase.ROUND_END, room.phase());
        assertTrue(room.nextRound());
        assertEquals(GameRoom.Phase.PLAYING, room.phase());
        for (int t = 1; t < 4; t++) {
            GameRoom.Player actor = room.people().get(room.charades().actor());
            assertTrue(room.act(actor.token, "begin", 0, 0));
            room.tick(Charades.TURN_MILLIS);
            assertTrue(room.nextRound());
        }
        assertEquals(GameRoom.Phase.MATCH_END, room.phase());
        assertEquals(Arrays.asList("علي"), room.matchWinnerNames());
    }

    @Test
    public void roomKeepsTheRightEndingBackUntilTheReveal() throws Exception {
        GameRoom room = new GameRoom(new Random(6));
        room.setContent(Content.words(asset("words-ar.txt")), Content.proverbs(asset("proverbs-ar.txt")));
        GameRoom.Player a = room.join(room.code(), "علي"), b = room.join(room.code(), "سارة");
        while (room.kind() != GameRoom.Kind.PROVERBS) room.cycleKind(1);
        assertTrue(room.start());
        ProverbQuiz q = room.quiz();
        assertTrue(room.phoneJson(a.token).contains("\"right\":-1"));
        assertTrue(room.phoneJson(a.token).contains("\"meaning\":\"\""));
        assertFalse(room.act(a.token, "answer", 9, 0));
        long now = System.currentTimeMillis();
        assertTrue(room.act(a.token, "answer", q.rightOption(), now));
        assertTrue("still hidden while سارة thinks", room.phoneJson(b.token).contains("\"right\":-1"));
        assertTrue(room.act(b.token, "answer", (q.rightOption() + 1) % 4, now));
        assertEquals(GameRoom.Phase.ROUND_END, room.phase());
        assertTrue(room.phoneJson(b.token).contains("\"right\":" + q.rightOption()));
        assertTrue(room.phoneJson(b.token).contains("\"meaning\":\"" + q.proverb().meaning + "\""));
        while (room.phase() != GameRoom.Phase.MATCH_END) {
            assertTrue(room.nextRound());
            if (room.phase() == GameRoom.Phase.PLAYING) room.tick(System.currentTimeMillis() + 60_000);
        }
        assertEquals(Arrays.asList("علي"), room.matchWinnerNames());
    }

    @Test
    public void wordGamesWillNotStartWithoutTheirLists() {
        GameRoom room = new GameRoom(new Random(6));
        room.join(room.code(), "a");
        room.join(room.code(), "b");
        while (room.kind() != GameRoom.Kind.CHARADES) room.cycleKind(1);
        assertFalse(room.start());
        while (room.kind() != GameRoom.Kind.PROVERBS) room.cycleKind(1);
        assertFalse(room.start());
        assertEquals(GameRoom.Phase.LOBBY, room.phase());
    }
}

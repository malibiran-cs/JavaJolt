import edu.batstateu.javajolt.entity.Player;
import edu.batstateu.javajolt.enums.Difficulty;
import edu.batstateu.javajolt.enums.JoltMessage;
import edu.batstateu.javajolt.enums.Topic;
import edu.batstateu.javajolt.game.GameSession;
import edu.batstateu.javajolt.service.AnswerTimerService;
import edu.batstateu.javajolt.types.IdentificationQuestion;
import edu.batstateu.javajolt.ui.swing.JoltSounds;
import edu.batstateu.javajolt.ui.swing.SoundEffect;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import javax.sound.sampled.AudioSystem;

// Pure UI sound selection; never opens an audio device or a Swing window.
public class JoltSoundRulesCheck {
    private static final int QUIZ_SIZE = 12;
    private static int checks;

    public static void main(String[] args) throws Exception {
        JoltMessage[] messages = {JoltMessage.NONE, JoltMessage.SPARK, JoltMessage.JOLT,
                JoltMessage.SURGE, JoltMessage.JAVAJOLT, JoltMessage.SHORT_CIRCUIT};
        SoundEffect[] changedSounds = {null, SoundEffect.JOLT_SPARK, SoundEffect.JOLT_JOLT,
                SoundEffect.JOLT_SURGE, SoundEffect.JOLT_JAVAJOLT, SoundEffect.JOLT_SHORT_CIRCUIT};
        for (JoltMessage before : messages) {
            for (int i = 0; i < messages.length; i++) {
                JoltMessage after = messages[i];
                SoundEffect expected = before == after ? null : changedSounds[i];
                if (JoltSounds.soundFor(before, after) != expected) {
                    throw new AssertionError("Unexpected Jolt sound: " + before + " -> " + after);
                }
                checks++;
            }
        }
        checkPerfectAttempt();
        checkImperfectAttempts();
        Path sound = Path.of("src/edu/batstateu/javajolt/ui/swing/assets/sfx",
                SoundEffect.JOLT_JAVAJOLT.getResourcePath());
        try (var audio = AudioSystem.getAudioInputStream(sound.toFile())) {
            check(audio.getFrameLength() > 0, "JavaJolt WAV is readable and nonempty");
        }
        System.out.println("ALL JOLT SOUND RULE CHECKS PASSED (" + checks + ")");
    }

    private static void checkPerfectAttempt() {
        GameSession session = newSession(Difficulty.BEGINNER);
        int javaJoltSounds = 0;
        for (int index = 1; index <= QUIZ_SIZE; index++) {
            session.setCurrentQuestionIndex(index);
            JoltMessage before = session.getLastJoltMessage();
            session.recordCorrect(10);
            SoundEffect sound = JoltSounds.soundFor(before, session.getLastJoltMessage());
            if (sound == SoundEffect.JOLT_JAVAJOLT) {
                javaJoltSounds++;
                check(index == QUIZ_SIZE, "JavaJolt only on the final correct answer");
            }
        }
        check(session.getLastJoltMessage() == JoltMessage.JAVAJOLT && javaJoltSounds == 1,
                "Perfect attempt triggers exactly one JavaJolt sound");
        check(JoltSounds.soundFor(session.getLastJoltMessage(), session.getLastJoltMessage()) == null,
                "Displaying JavaJolt again stays silent");
    }

    private static void checkImperfectAttempts() {
        AnswerTimerService timer = new AnswerTimerService();
        for (Difficulty difficulty : Difficulty.values()) {
            for (int timeoutIndex : new int[]{1, QUIZ_SIZE}) {
                for (boolean shield : new boolean[]{false, true}) {
                    GameSession session = newSession(difficulty);
                    for (int index = 1; index <= QUIZ_SIZE; index++) {
                        session.setCurrentQuestionIndex(index);
                        if (index == timeoutIndex) {
                            if (shield) session.armShield();
                            timer.applyTimeout(session);
                            check(session.isQuestionTimedOut(), "Timeout applied");
                        }
                        JoltMessage before = session.getLastJoltMessage();
                        session.recordCorrect(10);
                        check(JoltSounds.soundFor(before, session.getLastJoltMessage())
                                        != SoundEffect.JOLT_JAVAJOLT,
                                "Timeout disqualifies JavaJolt even at zero damage or with Shield");
                    }
                    check(session.getLastJoltMessage() == JoltMessage.SURGE,
                            "Timed-out run retains its ordinary milestone");
                    check(session.getCurrentStreak() == QUIZ_SIZE && session.getAccuracyPercent() == 100
                                    && session.getScoreEarned() == QUIZ_SIZE * 10,
                            "Timeout preserves correct streak, accuracy and score");
                }
            }
        }
        GameSession session = newSession(Difficulty.BEGINNER);
        for (int index = 1; index <= QUIZ_SIZE; index++) {
            session.setCurrentQuestionIndex(index);
            if (index == 2) session.recordMistake(0);
            else session.recordCorrect(10);
            check(session.getLastJoltMessage() != JoltMessage.JAVAJOLT,
                    "A mistake disqualifies JavaJolt");
        }
    }

    private static GameSession newSession(Difficulty difficulty) {
        var question = new IdentificationQuestion(1, "Test", Topic.VARIABLES, difficulty,
                "Test", List.of("answer"));
        return new GameSession(new Player("Jolt Check", 0), Topic.VARIABLES, difficulty,
                Collections.nCopies(QUIZ_SIZE, question));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}

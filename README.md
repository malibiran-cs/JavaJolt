<div align="center">

<img src="art-source/javajolt-intro.gif" alt="JavaJolt — Learn. Battle. Level Up." width="100%">

<h1>⚡ JavaJolt — A Gamified Java Learning System</h1>

<b>Learning Java doesn't have to feel like studying.</b>

<p>Knowledge is your weapon, code is your challenge, and every correct answer brings you closer to mastery.</p>

<img src="https://img.shields.io/badge/Java-21%2B-FF7A45?style=flat-square&logo=openjdk&logoColor=white" alt="Java 21+">
<img src="https://img.shields.io/badge/Interface-Swing-202227?style=flat-square" alt="Swing">
<img src="https://img.shields.io/badge/Gameplay-Singleplayer-202227?style=flat-square" alt="Singleplayer">
<img src="https://img.shields.io/badge/Mode-Offline-202227?style=flat-square" alt="Offline">

<br><br>

<a href="#the-adventure">Adventure</a> • <a href="#oop-pillars-in-action">OOP</a> • <a href="#gameplay">Gameplay</a> • <a href="#meet-the-characters">Characters</a> • <a href="#getting-started">Play</a> • <a href="#the-team">Credits</a>

</div>

---

## The Adventure

JavaJolt turns Java fundamentals into a battle-inspired learning adventure. Guided by **Jolty**, explore interactive lessons, challenge seven topic enemies, and unlock new difficulties through practice.

<div align="center">

<img src="src/edu/batstateu/javajolt/ui/swing/assets/characters/mascot/correct.png" width="140" alt="Jolty">

<b>Every great programmer starts at Level 1.</b>

<br><br>
<b>STUDY → BATTLE → EARN XP → LEVEL UP</b>

</div>

## OOP Pillars in Action

JavaJolt teaches object-oriented programming while putting its four pillars into practice. The following excerpts come directly from the application source.

| Encapsulation | Abstraction | Inheritance | Polymorphism |
| :---: | :---: | :---: | :---: |
| Protect | Simplify | Reuse | Adapt |

### 01 — Encapsulation

**Protecting player state.** Private attributes are accessed and modified through controlled methods. For non-negative damage and healing, the methods keep HP within its intended bounds.

[`Player.java`](src/edu/batstateu/javajolt/entity/Player.java#L14-L19)

```java
    private static final int STARTING_HP = 10;
    private String name;
    private int hp = STARTING_HP;
    private int maxHp = STARTING_HP;
    private int xp;      // persistent: written to the save file and restored on load
    private int score;   // cumulative score across quiz attempts; persisted
```

[`Player.java`](src/edu/batstateu/javajolt/entity/Player.java#L34-L42)

```java
    public int takeDamage(int damage) {
        hp = Math.max(0, hp - damage); 
        return hp;
    }

    public int heal(int amount) {
        hp = Math.min(maxHp, hp + amount);
        return hp;
    }
```

### 02 — Abstraction

**A common question contract.** The abstract `Question` class specifies what each question must do, leaving the implementation to its subclasses.

[`Question.java`](src/edu/batstateu/javajolt/Question.java#L38-L42)

```java
    // ANSWER EVALUATOR (each question type decides what "correct" means)
    public abstract boolean isCorrect(String userInput);

    // DISPLAY (each question type formats its own prompt)
    public abstract String display();
```

### 03 — Inheritance

**Shared foundations, specialized behavior.** `MultipleChoiceQuestion` extends `Question` and uses `super()` to initialize inherited attributes. The subclass then stores its choices and answer.

[`MultipleChoiceQuestion.java`](src/edu/batstateu/javajolt/types/MultipleChoiceQuestion.java#L10-L20)

```java
public class MultipleChoiceQuestion extends Question {
    private List<String> choices; // written as "A. ...", "B. ...", and so on
    private String answer;        // the correct LETTER only, e.g. "C" (no period)

    // CONSTRUCTOR
    public MultipleChoiceQuestion(int id, String question, Topic topic, Difficulty difficulty,
            String explanation, List<String> choices, String answer) {
        super(id, question, topic, difficulty, explanation);
        this.choices = choices;
        this.answer = answer;
    }
```

The graphical interface also reuses the abstract `Screen` class, which extends `JPanel`.

### 04 — Polymorphism

**One operation, multiple behaviors.** The same `isCorrect()` operation handles different question types through overridden methods.

**Multiple choice — letter validation**

[`MultipleChoiceQuestion.java`](src/edu/batstateu/javajolt/types/MultipleChoiceQuestion.java#L24-L28)

```java
    @Override
    public boolean isCorrect(String userInput) {
        String in = userInput.trim().replaceAll("[.)]$", "");
        return in.equalsIgnoreCase(answer);
    }
```

**Identification — normalized text matching**

[`IdentificationQuestion.java`](src/edu/batstateu/javajolt/types/IdentificationQuestion.java#L21-L26)

```java
    @Override
    public boolean isCorrect(String userInput) {
        String in = normalize(userInput);
        return acceptedAnswers.stream()
                              .anyMatch(answer -> normalize(answer).equals(in));
    }
```

**Code — program evaluation**

[`CodeQuestion.java`](src/edu/batstateu/javajolt/types/CodeQuestion.java#L36-L39)

```java
    @Override
    public boolean isCorrect(String userInput) {
        return JUDGE.judge(userInput, expectedOutput, requiredConcepts);
    }
```

**Runtime dispatch — one service, three implementations**

[`QuestionService.java`](src/edu/batstateu/javajolt/service/QuestionService.java#L172-L174)

```java
    public boolean isCorrect(Question question, String userInput) {
        return question.isCorrect(userInput);
    }
```

The actual implementation is chosen according to the runtime type of the `Question` object. This is dynamic dispatch, not three separate submission workflows.

---

## Gameplay

| Study | Battle | Progress |
| :---: | :---: | :---: |
| Interactive textbooks and examples | Timed quizzes, HP and enemy reactions | XP, levels, streaks and achievements |

| Beginner | Intermediate | Advanced |
| :---: | :---: | :---: |
| Learn the fundamentals | Strengthen your knowledge | Challenge your mastery |

- Multiple-choice, identification and code-answer questions
- Unlockable power-ups and difficulty progression
- Guided tutorial, answer explanations and detailed results
- Persistent local progress, high scores and achievement badges
- Customizable theme, SFX, background music and reduced motion

## Meet the Characters

### Jolty — Your Learning Companion

| Idle | Correct | Hurt |
| :---: | :---: | :---: |
| <img src="src/edu/batstateu/javajolt/ui/swing/assets/characters/mascot/idle.png" width="115" alt="Jolty idle"> | <img src="src/edu/batstateu/javajolt/ui/swing/assets/characters/mascot/correct.png" width="115" alt="Jolty correct"> | <img src="src/edu/batstateu/javajolt/ui/swing/assets/characters/mascot/hurt.png" width="115" alt="Jolty hurt"> |

### The Seven Challenges

Seven programming topics, seven original opponents. Each enemy keeps the same identity across all three difficulties.

<table>
<tr>
<td align="center" width="25%"><img src="src/edu/batstateu/javajolt/ui/swing/assets/characters/enemies/variables/idle.png" width="110" alt="Varadox"><br><b>Varadox</b><br><sub>Variables</sub></td>
<td align="center" width="25%"><img src="src/edu/batstateu/javajolt/ui/swing/assets/characters/enemies/operators/idle.png" width="110" alt="Operax"><br><b>Operax</b><br><sub>Operators</sub></td>
<td align="center" width="25%"><img src="src/edu/batstateu/javajolt/ui/swing/assets/characters/enemies/decisions/idle.png" width="110" alt="Ifrit"><br><b>Ifrit</b><br><sub>Decisions</sub></td>
<td align="center" width="25%"><img src="src/edu/batstateu/javajolt/ui/swing/assets/characters/enemies/loops/idle.png" width="110" alt="Infinitux"><br><b>Infinitux</b><br><sub>Loops</sub></td>
</tr>
<tr>
<td align="center" width="25%"><img src="src/edu/batstateu/javajolt/ui/swing/assets/characters/enemies/arrays/idle.png" width="110" alt="Indexius"><br><b>Indexius</b><br><sub>Arrays</sub></td>
<td align="center" width="25%"><img src="src/edu/batstateu/javajolt/ui/swing/assets/characters/enemies/exception/idle.png" width="110" alt="Exceptor"><br><b>Exceptor</b><br><sub>Exception Handling</sub></td>
<td align="center" width="25%"><img src="src/edu/batstateu/javajolt/ui/swing/assets/characters/enemies/oop/idle.png" width="110" alt="Polymorphus"><br><b>Polymorphus</b><br><sub>Object-Oriented Programming</sub></td>
<td align="center" width="25%"><img src="src/edu/batstateu/javajolt/ui/swing/assets/characters/mascot/correct.png" width="110" alt="Jolty"><br><b>Jolty</b><br><sub>Your companion</sub></td>
</tr>
</table>

All eight characters feature the team's original Aseprite artwork, with Idle, Correct and Hurt expressions. Enemy identities come from [`EnemyRoster.java`](src/edu/batstateu/javajolt/data/EnemyRoster.java).

<details>
<summary><b>Explore all character expressions</b></summary>

<img src="art-source/CHARACTER_VARIANTS_PREVIEW.png" alt="Original character expressions" width="100%">

[Character art integration](CHARACTER_ART_INTEGRATION.md) · [Editable artwork](art-source/characters/)

</details>

## Achievement Showcase

<div align="center">

<img src="src/edu/batstateu/javajolt/ui/swing/assets/achievements/first_steps.png" width="80" alt="First Steps">
<img src="src/edu/batstateu/javajolt/ui/swing/assets/achievements/topic_explorer.png" width="80" alt="Topic Explorer">
<img src="src/edu/batstateu/javajolt/ui/swing/assets/achievements/beginner_master.png" width="80" alt="Beginner Master">
<img src="src/edu/batstateu/javajolt/ui/swing/assets/achievements/advanced_master.png" width="80" alt="Advanced Master">
<img src="src/edu/batstateu/javajolt/ui/swing/assets/achievements/xp_legend.png" width="80" alt="Xp Legend">

<br><i>Small victories. Bigger milestones.</i>

</div>

## A Look Inside JavaJolt

<div align="center">
<img src="art-source/screenshots/Title%20Screen.png" width="100%" alt="Title screen">
</div>

| Main Dashboard | Quiz Battle |
| :---: | :---: |
| <img src="art-source/screenshots/Dashboard.png" width="100%" alt="Dashboard"> | <img src="art-source/screenshots/Quiz%20Screen.png" width="100%" alt="Quiz"> |
| Interactive Textbook | Topic Selection |
| <img src="art-source/screenshots/Textbook%20Screen.png" width="100%" alt="Textbook"> | <img src="art-source/screenshots/Topic%20Selection.png" width="100%" alt="Topic selection"> |

<details>
<summary><b>Explore the welcome screen and Control Center</b></summary>

<img src="art-source/screenshots/Welcome%20Screen.png" width="100%" alt="Welcome screen">
<img src="art-source/screenshots/Settings%20Control%20Center%20Dark.png" width="100%" alt="Settings dark mode">
<img src="art-source/screenshots/Settings%20Control%20Center%20Light.png" width="100%" alt="Settings light mode">

</details>

## Why JavaJolt?

Programming can feel repetitive or intimidating when practice lacks immediate feedback. JavaJolt combines structured lessons, active practice and visible progression to make the fundamentals more approachable.

Designed for beginners, technology students, independent learners and educators. It aims to reinforce Java concepts, motivate continued practice, help learners track progress and demonstrate practical OOP.

## Program Structure & Technologies

| Component | Responsibility |
| :--- | :--- |
| `GameApplication` | Application entry point |
| `Question`, `types/` | Shared question contract and specialized implementations |
| `entity/`, `game/` | Player state, enemy and session models |
| `service/` | Gameplay, learning, evaluation and persistence |
| `ui/swing/` | Interface, navigation, graphics and sound |
| `data/` | Question banks and packaged lessons |
| `art-source/` | Original Aseprite artwork and documentation assets |

**Java 21+ · Swing · AWT/Java2D · Java Sound API · Java Properties/File I/O · Aseprite · Git/GitHub · VS Code**

<details>
<summary><b>Soundtrack, accessibility and application icon</b></summary>

Nine original WAV tracks cover menus, textbooks and each quiz topic. Master volume affects music and sound effects; separate music and SFX preferences are available. See [soundtrack documentation](src/edu/batstateu/javajolt/ui/swing/assets/music/README.txt) and [Control Center documentation](SETTINGS_CONTROL_CENTER.md).

For a Windows desktop shortcut, choose `art-source/icons/javajolt.ico` in the shortcut's **Properties > Shortcut > Change Icon**. The launcher remains a batch file. See [artwork documentation](art-source/README.md#official-application-icon).

</details>

## Getting Started

**Requirements:** JDK 21 or newer. JavaJolt is an offline desktop application.

### Windows launcher

Extract the project, open the project directory, and double-click `RUN_JAVAJOLT.bat`.

### Manual compilation

From the project root:

```cmd
javac -encoding UTF-8 -d out -sourcepath src src/edu/batstateu/javajolt/GameApplication.java
java -cp out edu.batstateu.javajolt.GameApplication
```

### VS Code

Open the project root, configure JDK 21+, open `GameApplication.java` and select **Run** above the main method. Keep the working directory at the project root so assets and lessons resolve correctly.

For automated verification on Windows, run `RUN_TESTS.bat`.

## What's Next?

JavaJolt is an educational prototype, currently desktop-only, single-player and offline with local saves. Future improvements may include expanded content, more accessibility options, optional cloud saves and wider platform testing.

---

## The Team

<div align="center">

<b>OOP 101 — Final Project</b>

<i>Built with creativity, collaboration, and a little electricity.</i>

</div>

<table>
<tr>
<td align="center" width="33%">
<img src="art-source/credits/paint.gif" alt="Animated paint palette and brush" width="120"><br>
<h3>Rodhel N. Condicion</h3>
<b>Lead Artist &amp; Designer</b><br><br>
Co-Developer<br>Documentation<br>System Testing
</td>
<td align="center" width="33%">
<img src="art-source/credits/computer.gif" alt="Animated retro computer" width="120"><br>
<h3>Shakeel M. Hong</h3>
<b>Lead Developer</b><br><br>
GUI Implementation<br>Audio Integration<br>Feature Implementation<br>System Polishing
</td>
<td align="center" width="33%">
<img src="art-source/credits/gear.gif" alt="Animated rotating gear with quality check" width="120"><br>
<h3>Mark Angelo R. Malibiran</h3>
<b>Project Manager &amp; System Integrator</b><br><br>
Content Implementation<br>UI Integration<br>System Coordination<br>Co-Artist &amp; Co-Developer
</td>
</tr>
</table>

<div align="center">

<img src="src/edu/batstateu/javajolt/ui/swing/assets/characters/mascot/idle.png" width="100" alt="Jolty">

<b>Keep Learning. Keep Coding. Keep Jolting.</b>

<sub>Learn • Battle • Level Up</sub>

</div>

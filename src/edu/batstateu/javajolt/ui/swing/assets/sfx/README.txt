JavaJolt Sound Effects
======================

Folder:  src/edu/batstateu/javajolt/ui/swing/assets/sfx/

All sound effects live here, grouped in one subfolder per group.
Sounds are played only by the Swing layer (see ui/swing/UiSounds).
Services and entities never play sounds.

CURRENT FILES
-------------
ui/button_hover.wav   Mouse enters a button.
ui/button_click.wav   Previous click sound, kept for reverting.
ui/button_click2.wav  Mouse presses a button (trial; button_click.wav kept for reverting).
ui/answer_correct.wav    Correct-answer feedback.
ui/answer_incorrect.wav  Incorrect-answer feedback.

jolt/jolt_spark.wav          Newly displayed SPARK milestone.
jolt/jolt_jolt.wav           Newly displayed JOLT milestone.
jolt/jolt_surge.wav          Newly displayed SURGE milestone.
jolt/javajolt.wav            Newly displayed JAVAJOLT for a quiz with no mistakes or timeouts.
jolt/jolt_short_circuit.wav  Newly displayed SHORT CIRCUIT message.

timer/timer_countdown_3.wav  Four beeps at 0, 1, 2 and 3 seconds, followed by decay.

Original file names (kept for provenance and license checks):
  button_hover.wav  <-  lesiakower-minimalist-button-hover-sound-effect-399749.wav
  button_click.wav  <-  u_uev3l0tolc-buttonon-521345.wav
  jolt_spark.wav          <-  spark.wav
  jolt_jolt.wav           <-  jolt.wav
  jolt_surge.wav          <-  surge.wav
  jolt_short_circuit.wav  <-  short_circuit.wav
  timer_countdown_3.wav   <-  countdown_3.wav
License / attribution: to be confirmed by the owner.

NAMING RULES
------------
- Lowercase snake_case: <group>_<event>.wav   (button_hover, answer_correct)
- One subfolder per group: ui/, jolt/, timer/, later gameplay/, etc.
- Do not rename a file without updating its SoundEffect constant.

FORMAT RULES
------------
- WAV, uncompressed 16-bit PCM, 44.1 kHz. The answer files are mono;
  the other current WAVs are stereo.
- Keep effects short (under about 1 second) so they can restart instantly.
- Looping ambience and timed countdown files can be longer.
- Do not re-encode or edit the files in code. Adjust loudness with the
  volume value in SoundEffect, not by changing the WAV.

HOW TO ADD A SOUND
------------------
1. Drop the WAV in the right group folder (create the folder if needed).
2. Add one constant to SoundEffect with the file path and its volume.
3. Play it from the Swing layer with UiSounds.play(SoundEffect.YOUR_SOUND).

UiSounds.loop(effect) starts a continuous loop without restarting a running clip.
UiSounds.stop(effect) stops a loaded clip. UiSounds.playFrom(effect, startMillis)
starts at a millisecond offset; negative offsets clamp to zero, offsets at or
beyond the clip length do nothing.

HOW TO CHANGE VOLUME
--------------------
Open SoundEffect.java and find the line marked "VOLUME TUNING".
Each effect has its own number:
  0.0 = mute, 1.0 = the file's original loudness, above 1.0 = boost.
Save, then recompile or rerun with RUN_JAVAJOLT.bat.

JAVAJOLT PLAYBACK
-----------------
Owner-supplied javajolt.wav is registered as SoundEffect.JOLT_JAVAJOLT at 1.5f
(1.5 times original amplitude, about +3.52 dB before master/mixer limits).
JoltSounds plays it once when the answer changes the message to JAVAJOLT;
refreshing the same message does not replay it. It never loops.
This is SFX: master volume and All sound effects control it. Music, button,
answer feedback and countdown controls do not gate Jolt milestone sounds.
Any timeout (including zero damage or Shield) disqualifies JAVAJOLT for that
attempt, while ordinary streaks, score and accuracy retain their existing rules.

While this jingle actually plays, MainWindow uses MusicDucking to fade music
to 0.45 of its current settings in 120 ms, then fade back over 350 ms after
the clip's STOP/CLOSE event. Other effects keep their own volume. These tuning
constants live in MusicDucking.java; the jingle's base gain lives in SoundEffect.
Muted, unavailable or failed-to-start jingles do not duck music. Early stops
release ducking too. Music settings remain authoritative during fades and scene
changes; no preferences or WAV bytes are changed. Window disposal cancels fades.
RUN_TESTS.bat includes JingleDuckingCheck; optional --probe-audio additionally
checks native START, natural WAV completion and resulting music duck/recovery
using quiet jingle playback and a fake music device. Listening balance is manual.

COUNTDOWN TUNING (OST PHASE 2)
------------------------------
SoundEffect.TIMER_COUNTDOWN("timer/timer_countdown_3.wav", 0.75f) is the exact
base-amplitude setting. At master 100 the amplitude is 0.75 (about -2.50 dB);
at master 50 it is 0.375. The WAV and every other effect are unchanged.
This is linear amplitude, not a guaranteed perceived-loudness percentage.
Recompile/rerun after changing the enum. Further tuning requires owner review.

The existing master, SFX and countdown toggles still gate playback; music
preferences do not gate SFX. MainWindow's warning lead remains 3000 ms, with
unchanged playFrom offsets and stop behavior on submission/navigation/Time Stop.
RUN_TESTS.bat includes CountdownSoundCheck. Its optional --probe-audio mode also
checks actual Java Sound gain/gates and final-three-second timing with temporary
Swing/save fixtures; use isolated test preferences as shown in the Phase 2 report.
Listen over topic music on Windows to approve the final balance.

JavaJolt Original Soundtrack
===========================
Owner-composed audio supplied in JavaJolt OST.zip, 29 November 2026.
Original WAV bytes are copied unchanged; no processing, normalization or edits.
All nine files: uncompressed signed PCM, stereo, 44,100 Hz, 16-bit.

Original file (inside JavaJolt OST/)                 Runtime file             Seconds
Title.wav                                          title.wav                 63.43
Textbook.wav                                       textbook.wav              45.77
Variables ~ Initializing....wav                     variables.wav             67.25
Operators ~ Derelict Operation.wav                  operators.wav             64.73
Decisions ~ Deluge of Choices.wav                   decisions.wav             54.07
Loops ~ Roundabout Rondo.wav                        loops.wav                 64.00
Arrays ~ A Certain Hero_s Hymn.wav                  arrays.wav                89.60
Exception Handling ~ Amalgamation.wav               exception_handling.wav    85.36
OOP ~ END.wav                                      oop.wav                  114.85

Total: 114,498,076 bytes (109.2 MiB); largest: oop.wav, 20,259,764 bytes.
Only this runtime copy belongs in Git; do not add the source ZIP.
MusicIntegrationCheck verifies PCM headers and original SHA-256 when the ZIP
is available beside the project, and verifies resources without the ZIP too.

PLAYBACK
MusicTrack explicitly maps the seven Topics; MusicRouting maps accepted scenes.
Title spans Title, Welcome, tutorial choice/tutorial, menus, Settings,
achievements and regular Results. Textbook begins only after page loading and
accepted navigation. A regular quiz uses its session topic at every difficulty.
Modal dialogs, answers, timer events and page changes keep the existing track.
Title restarts after study/battle. Retry after Results starts the topic at zero.

MusicPlayer owns one lazily opened Clip and one serialized daemon worker per
window. It closes the old line before loading another and discards stale loads.
Clip.loop(LOOP_CONTINUOUSLY) loops the entire original file without altered
endpoints or crossfade. Streams close after loading. No nine-track preload.
Opening/closing runs off the EDT; actual scene display never waits for audio.

Music off or master/music zero stops playback, retaining its current frame.
The same scene resumes there. A scene change while muted closes the old clip,
remembers the new track, and waits until audible to load it from frame zero.
Positive gain changes do not restart. Disposal closes the line and shuts down
the worker, including any in-flight open. Hiding/minimizing keeps playback.

Resource lookup: packaged classpath first, then source-tree paths from project
root (also JavaJolt/ and JavaJolt-main/). Existing batch launchers need no change.
When packaging classes, include assets/music/ at its matching classpath path.

TUNING AND SETTINGS
MusicTrack.java is the sole track base-gain location: every entry is 1.0f.
Keep these values at unity unless the owner approves different tuning.
AppSettings stores musicEnabled=true and musicVolume=100 by default, independently
from SFX. Master affects both. Music amplitude = base * master/100 * music/100
* transient ducking gain (normally 1.0). While the perfect JavaJolt jingle plays,
MusicDucking fades that gain to 0.45 in 120 ms and back to 1.0 in 350 ms after
actual playback ends or stops. Ducking follows scene switches without restarting
the current track, preserves mute/volume settings, and never writes preferences.
JavaSoundMusicBackend converts positive amplitude with 20*log10(amplitude),
clamped to the mixer range. Zero is stopped, not minimum-dB playback.
Without MASTER_GAIN, original unity playback is allowed; non-unity playback
stays paused/silent and logs once per loaded clip. Returning to unity can resume.
Missing/unsupported assets or mixer/runtime failures log concise diagnostics,
release resources and leave gameplay/SFX available. Failed loads retry after
changing to another track and back; same-track preference refreshes never retry.

Owner listening verification is still required for loop seams, clipping, balance,
all scene routes and saved preferences on a real Windows audio device. See
progress-documentations/change-reports/ost-phase-1-audio-integration.md.

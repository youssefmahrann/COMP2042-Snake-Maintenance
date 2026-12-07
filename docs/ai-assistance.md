# AI assistance record

## Rainbow coin fix — 19 November 2026

- Codex read the coursework brief, inspected the existing game and Git history, and identified the duplicate spawn condition that prevented Rainbow coins from appearing.
- Codex proposed the fix. After approval, it extracted and documented the coin selection rules, connected them to the game controller, and wrote parameterized JUnit tests.
- Codex ran the before-and-after suites. The before run reproduced one expected failure, and the fixed run passed all 31 tests, including the seven direction-validation tests.
- The student saved the test screenshots. Codex reviewed them, checked the branch and diff, reran the suite, and assisted with the commits and pull request.
- The recorded verification covers automated tests. A manual gameplay result has not been confirmed.

## Obstacle placement fix

- Codex reproduced the coordinate and overlap defects with deterministic JUnit tests, implemented placement from free cells, and verified the Silver coin capacity and win-target behavior.
- Codex prepared a temporary copy of baseline commit 4ac2dfb with the original placement rules and the two regression tests. The visible VS Code terminal run reported 33 tests and two expected failures. Its original output is saved in docs/evidence.
- The saved-log screenshots show the original failing and passing Maven runs. The fixed branch passed all 37 JUnit tests, including the existing Rainbow coin and direction-validation tests. Manual gameplay testing has not been confirmed.

## Coin spawning and full-board handling

- Codex traced coin placement and the win path, added a deterministic reproducer for the original retry loop, and implemented the shared free-cell scan and final-coin handling.
- Codex added regression tests for scoring once, continuing when space remains, skipping replacement after a win, and resetting the win target. The before run had one expected failure in 39 tests. The clean fixed run passed all 44 JUnit tests.
- The student captured screenshots from the saved Maven output and reported that all 44 tests passed. Codex verified the evidence files and kept the original Surefire reports outside the repository. Live gameplay was not confirmed.

## Snake collision fix

- Codex traced movement, wraparound, and growth, then wrote deterministic tests that reproduced four missed wrapped obstacle collisions and one missed short-snake self-collision.
- Codex updated movement to check the wrapped landing cell and account for whether the tail vacates it. Additional JUnit cases cover walls, safe wrapping, the Blue coin effect, growth, and collision state after reset.
- The before run reported 49 tests with 5 expected failures. The clean fixed run passed all 63 tests, including the 44 existing tests. The student captured screenshots from the saved Maven output. Manual gameplay testing has not been confirmed.

## GameView rendering ownership

- Codex reviewed the controller and view boundaries, then moved scene layout, status styling, sprite selection, and fullscreen scaling into GameView in separate edits.
- Codex ran the clean 63-test baseline and the final 87-test suite, including 24 presentation tests. Both original UTF-8 logs are in docs/evidence. Surefire reports were archived outside the repository.
- Codex ran an automated JavaFX launch check through the existing FXML Start action. The game scene opened with its initial status labels. The student supplied before-and-after test screenshots and confirmed the automated results. The student has not confirmed manual visual gameplay or fullscreen testing.

## GameView fullscreen follow-up

- Codex reproduced the native Escape issue with JavaFX Robot. The event trace showed the stage leave fullscreen before the controller received Escape.
- Codex synchronized canvas size, drawing scale, and label styling with the stage fullscreen property and handled the Escape event associated with that exit.
- The clean Maven run passed all 87 tests. The automated Windows check verified repeated fullscreen entry, native Escape, Minus, stage-driven exit, repainting and status labels, and a separate windowed Escape returning to the menu. Manual visual checks have not been confirmed.

## Shared menu and game fullscreen shortcuts

- The student confirmed that F worked in the game and reported that the main menu did not respond. Codex shared the F and Escape handling between both screens, scaled the existing menu layout to fit, and carried the display mode across stage changes.
- Codex added and ran a desktop JavaFX Robot check for both screens, menu layout bounds, and fullscreen and windowed transitions. All 87 JUnit tests passed. The student subsequently confirmed manual F-key fullscreen testing on the main menu and during gameplay.

## GameSession extraction

- Codex extracted the gameplay tick, coin effects, and restart into a plain Java GameSession, then wired the controller and renderer to its status and detached board snapshots.
- The clean Maven baseline passed 87 tests. The integrated clean build passed 97 tests, including ten new headless session tests. Original UTF-8 logs are in docs/evidence and Surefire reports are archived outside the repository.
- Codex ran the JavaFX Robot diagnostic after integration. The menu-to-game launch, keyboard fullscreen controls, and screen transitions passed. The student confirmed manual verification of movement, coin collection, collisions, restart, F-key fullscreen, and Escape navigation.
- Codex added a Silver regression for a board with room for one of three requested obstacles. The final Maven suite passed 98 tests. In a temporary copy, removing the win-target adjustment made the permanent regression fail on an unexpected replacement coin draw. A temporary direct assertion also showed the target stayed at four instead of falling to three. The permanent test uses no reflection because the full-board fallback can report victory even when the score target is incorrect.
- Codex added a standalone check of the real JavaFX input handler and timeline. It verified reverse-direction rejection, one accepted turn per tick, and a fresh turn on the following tick. The first run logged a shutdown exception after its movement assertions passed. The corrected harness passed on rerun, and the subsequent clean Maven build passed all 98 tests.

## Challenge Levels

- The student approved the level layouts and collection quotas. Codex added the Challenge campaign, reachable coin placement, score banking, and retry and advance rules while retaining Classic's rules.
- Codex wired the second menu option and Challenge HUD and added scripted JUnit and JavaFX Robot checks. The clean baseline passed all 98 tests. The first headless implementation run passed 106 tests before the UI and the additional Silver reachability case were added.
- The integrated clean Maven suite passed all 107 tests, including the 98 baseline tests and nine Challenge tests, with zero failures, errors or skips. Its UTF-8 output is in docs/evidence and the Surefire reports were archived outside the repository.
- The JavaFX Robot and controller input diagnostics both exited with code 0. They verified both menu launch paths, fullscreen and Escape transitions, Challenge HUD updates through an Open Grid clear, Enter advancement to Chicane, Tab retry after collision, and the one-turn-per-tick rule. Manual Challenge gameplay has not been confirmed.
- After the student's review, Codex fixed tail sprite orientation across horizontal and vertical seams and strengthened the Chicane test with an independent list of all 18 approved obstacle coordinates. The clean offline suite passed 111 tests with zero failures, errors or skips. Both JavaFX diagnostics passed again, including a pixel comparison of the rendered tail at all four seams against equivalent interior sprites. The new logs are in docs/evidence, and the Surefire reports were archived outside the repository.
- The student reported that Challenge felt too easy and that obstacles were not visible during their playthrough. Codex traced the original layouts and render path, checked connectivity of the proposed layouts, and implemented the student's approved 10/15/20 coin quotas, wall layouts and 9.0/9.5/10.0 tick rates. Challenge allows one Silver obstacle effect per attempt independently of fixed walls. Codex updated the deterministic session and desktop pixel checks.
- The revised clean offline Maven build passed 115 tests with zero failures, errors or skips. Both JavaFX diagnostics exited with code 0. Pixel checks passed in windowed and fullscreen Open Grid, and in windowed Chicane before and after retry. The diagnostic also verified clearing Open Grid, advancing with Enter, and retaining banked score on retry. The student confirmed that the revised Challenge Mode passed their manual gameplay check.
- Some earlier execution requests were rejected before the checks started. The saved JavaFX runs completed successfully and include startup warnings about classpath loading and the FXML version.

## Persistent High Scores

- The student approved separate Classic and Challenge top-ten tables, local JSON storage, and a name prompt at qualifying results. Codex implemented the Gson store, recovery backups, deterministic ordering, and a once-per-round or once-per-campaign submission gate. Score file access runs on a background thread.
- The clean baseline passed 115 tests. The final offline clean package build passed 125 tests with zero failures, errors or skips. The first offline package attempt could not resolve a packaging plugin, so Codex preserved that output and ran Maven with dependency resolution before the successful offline rerun.
- The initial desktop check found that replacing the menu scene dropped fullscreen on the leaderboard. Codex kept the existing scene and changed its content instead. All three desktop diagnostics passed on rerun using temporary storage, including separate tables, name field focus, saving, skipping, retry, Escape, and fullscreen.
- The first Maven launch smoke run opened and closed the Snake Game window and reported BUILD SUCCESS, but the harness did not capture a numeric exit code. Codex corrected the harness and preserved both logs. The rerun verified that the window opened and closed gracefully, Maven exited with code 0, and no smoke-test processes remained. Manual High Scores verification has not been confirmed.
- After the final review, Codex added a bounded sidecar file lock around leaderboard updates, flushed temporary score files before replacement, deferred window closure during active saves, and surfaced qualification failures. Codex added tests for simultaneous writers, lock contention across JVMs, deferred close, stale callbacks and completion of a real Challenge campaign. The clean offline package build passed 133 tests with zero failures, errors or skips. The new Maven log is in docs/evidence and Surefire reports were archived outside the repository.
- All three JavaFX desktop diagnostics passed again on the updated packaged build. Deferred-close decisions were tested with controlled headless completion signals.
- Codex added deterministic replacement tests that simulate a filesystem refusing atomic moves and an unrelated I/O failure before replacement. The tests verified successful fallback, temporary-file cleanup, and lock release after the failure. The full offline clean package then passed 135 tests with zero failures, errors or skips. The Maven log is in docs/evidence and Surefire reports were archived outside the repository.
- All three JavaFX diagnostics exited with code 0 against the final 135-test packaged build, using isolated temporary leaderboard storage. The output is in docs/evidence/persistent-leaderboard-final-desktop.txt. Manual gameplay verification for the leaderboard was not performed.

## Graphics and Menu Redesign

- The student approved the visual design and asked Codex to preserve gameplay, keyboard controls, and fullscreen behavior. Codex redesigned the FXML menu, applied a shared dark arcade theme, and styled the board HUD, leaderboard, and score-entry panel.
- Codex replaced the runtime sprite snapshots with original Canvas artwork for the snake, coins, grid, and obstacles. The five coin types use distinct symbols. Codex updated the presentation tests and desktop checks for orientation, obstacle visibility, progress, and compact layouts.
- The offline clean baseline and first integrated offline package build each passed 135 tests with zero failures, errors or skips. Codex captured the original menu, Challenge board, and leaderboard using JavaFX scene snapshots and archived Surefire reports outside the repository.
- The first integrated desktop check passed menu and game fullscreen transitions but stopped when Left did not move the scripted Challenge snake. Codex made the progress indicator non-interactive and explicitly focused the game viewport. The execution request to verify that correction was rejected before it ran. The remaining diagnostics, revised screenshots and launch smoke test are pending.
- The student supplied a CRT arcade reference and replaced the earlier visual direction. Codex drew the curved menu glass, reflections, scanlines and original pixel title in Canvas, applied the purple and amber styling to gameplay and High Scores, and displayed the existing leaderboard maximum on the menu. The reference image was not bundled.
- The CRT offline clean package passed all 135 tests with zero failures, errors or skips. All three JavaFX diagnostics exited with code 0, including the previously failing Challenge sequence, the Tab selection arrow, the menu HI-SCORE value and a compact 354×428 viewport. New UTF-8 logs are in docs/evidence. The CRT screenshot capture request was rejected before it ran. Manual visual or gameplay verification has not been confirmed for this redesign.
- The student provided a separate black arcade reference for High Scores. Codex added original bitmap lettering, a yellow selected row, three columns, and a separate date detail while retaining the two leaderboard modes and native selection. The offline package and all three desktop diagnostics passed, and Codex captured the menu, board and populated leaderboard with isolated example scores. After inspecting the capture, Codex centered the columns and right-aligned the score header. Execution approval for the final spacing check and recapture was rejected before they ran.
- The final alignment build passed 135 tests and packaged successfully. Codex captured and inspected the centered leaderboard with ten temporary example scores and fourth place highlighted. An instrumented desktop rerun confirmed that uppercase F entered the focused name field without changing fullscreen. Codex corrected the case-sensitive diagnostic assertion, and the leaderboard diagnostic then exited 0. Earlier output was preserved.

## In-game CRT theme matching

- The student asked Codex to match gameplay to the approved CRT menu. Codex reused the original bezel behind the board, matched the HUD and outcome styling, and added desktop checks for unobstructed board bounds in windowed, fullscreen and compact layouts.
- The offline clean package passed 135 tests with zero failures, errors or skips, and all three desktop diagnostics exited with code 0. Codex captured and inspected the Classic, Challenge, fullscreen and compact gameplay screenshots. After an earlier execution request was rejected, the standalone Maven launch check opened and closed the Snake Game window gracefully. Java and Maven exited with code 0, and no smoke-test processes remained. Manual gameplay verification has not been confirmed.

## Help menu and randomized Challenge layouts

- Codex checked the keyboard handlers and coin effects before adding How to Play to the CRT menu. The guide uses the existing coin artwork and reads point values and the Rainbow speed bonus from the game classes.
- Codex used validated reflections and shifts of the existing level patterns to vary Challenge walls at launch and restart. The new tests check seeded repeatability, layout differences, clear starting cells, bounds and connectivity. Existing scripted campaign tests still verify progression, scoring and coin effects using explicit layouts.
- The offline clean package passed 144 tests with no failures, errors or skips. All three JavaFX desktop diagnostics exited 0, including the new windowed and fullscreen help checks. The initial screenshot command was blocked before execution. The corrected run captured all five screenshots and verified that Tab changed the rendered Open Grid obstacle coordinates. Manual gameplay verification has not been confirmed.
- The final review checked the help text against the input handlers and coin effects and reviewed the Classic and Challenge paths. The final offline package log records 144 tests with no failures, errors or skips and BUILD SUCCESS. The final fullscreen and controller diagnostics exited 0. The initial High Scores invocation lacked the required temporary score-file argument, and a rerun failed during Java command setup. The available successful High Scores rerun logs record exit code 0. Execution approval for the unclipped coin-guide capture was declined. The earlier desktop log and screenshots were retained.
- A later JavaFX capture succeeded and saved `docs/evidence/coin-guide-full.png` at 551 × 400 pixels. Codex visually inspected the image and confirmed that the Regular, Gold, Rainbow, Blue and Silver rows were fully visible. The capture used a taller viewport in the diagnostic only. Codex also corrected the Classic objective text to describe both ways to win.

## Game Over actions and gameplay coin guide

- Codex added CRT-styled Try Again and Main Menu actions for Classic and Challenge losses. Both actions reuse the existing retry and navigation paths. Leaving via the game controller stops the timeline and invalidates pending score UI callbacks.
- Codex added a compact coin reference below the gameplay HUD using the existing coin artwork, and added checks for coin descriptions, mouse and keyboard actions, and layout. The offline package and the build after the layout fix both passed 149 tests with zero failures, errors or skips.
- The first desktop run found a Challenge bezel overlap after exiting fullscreen. Codex updated board sizing to account for the measured HUD height. The next run passed that transition, compact viewport checks and the Game Over overlap check, then failed the first native Retry click. Codex updated the diagnostic to move the pointer before clicking on a separate step. Execution approval for the updated run was declined. Controller input passed both runs. High Scores passed the first run, then failed at its menu fullscreen check on the rerun. Full mouse and keyboard verification, screenshots and manual gameplay verification remain pending.
- Codex moved the loss actions into a centered overlay on the existing gameplay scene, reused the High Scores bitmap lettering, and retained the score prompt above the overlay. The desktop fixtures now check centering, underlying HUD separation, and Enter retry on the same Challenge level. Execution approval for the overlay build and diagnostic run was declined before launch. The earlier 149-test package result predates the overlay.
- The final offline Maven clean package passed all 149 tests with zero failures, errors or skips. FullscreenKeyboardCheck, GameControllerInputCheck and HighScoresDesktopCheck each exited with code 0. The desktop checks verified TRY AGAIN and MAIN MENU by mouse click, Enter and Space in both Classic and Challenge, immediate Tab retry, preservation of banked Challenge scores, and high-score prompt priority. Codex captured and visually inspected the Classic windowed and Challenge fullscreen Game Over screenshots. Manual gameplay verification remains unconfirmed.

## Smooth snake movement and fullscreen layout

- Codex interpolated snake drawing between committed grid snapshots while retaining the gameplay Timeline and grid-based scoring and collision logic. Regression tests cover fractional movement, edge wrapping and growth. A desktop trace found that a queued visual callback could finish a move after pause. Codex invalidated those callbacks and resumed from the saved fraction. The focused pause diagnostic passed in Classic and Challenge.
- The offline Maven suite passed 156 tests with zero failures, errors or skips before the final layout and diagnostic changes. The final offline test-compile passed. The focused motion check captured Classic and Challenge wrapping, intermediate frames and Challenge Game Over. Earlier failure logs were retained.
- A bounds probe reproduced a misplaced Challenge grid after leaving fullscreen. Codex placed the board, HUD and bezel from one viewport layout pass. A later native Escape probe received no scene event, while the programmatic exit and compact resize checks passed. The separate menu bounds probe found no clipping in settled windowed or fullscreen returns. Codex kept the background assertion and expanded it to cover all four menu actions after JavaFX layout.
- The final desktop run passed FullscreenKeyboardCheck, GameControllerInputCheck and HighScoresDesktopCheck, each with exit code 0. It covered native fullscreen transitions, Challenge bezel and compact bounds, Game Over button actions, banked Challenge points and high-score prompt behavior. Manual gameplay verification remains unconfirmed.

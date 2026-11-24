# TASKS (rules + queue for Claude Code)

## PROJECT RULES (apply to every task)
- Android app, pure Java, UI is built in code (no XML layouts). Package path: app/src/main/java/com/todo/app/
- Read ONLY the files listed in each task. Do not explore the repo, no broad greps. If you need one symbol, grep that exact symbol only.
- Do not ask questions. Make reasonable decisions and state them in one line at the end.
- Minimal diffs. No unrelated refactors, no renaming public methods, no new dependencies.
- All user-facing strings are Arabic, simple Modern Standard Arabic (no Levantine slang). Digits go through Fmt.n(context, ...). Must work in RTL and dark mode.
- Use existing helpers: Ui (dp, dpf, text, row, group, addRow, rect, enter, tick, toast, undoToast), Forms, Pick, Anim, Bus, Store, Fmt.
- After finishing: run `./gradlew assembleDebug` if available, fix compile errors, then reply with a max 10-line summary. No long explanations.
- Commit with a short message after each task.

## TASK 1: Performance
Files: Store.java, Block.java, Subject.java, Exam.java, Bus.java, Scene.java, Glow.java, TabView.java, PlanTab.java (only refresh()), BaseActivity.java.
1. Store: static volatile int `version`, bumped inside putArray() and any write that changes BLOCKS/SUBJECTS/EXAMS. Also bump in Backup.restore.
2. Block/Subject/Exam: cache parsed list with the Store version; all() returns fresh copies (callers mutate objects). Return types unchanged.
3. Bus: keep listen/unlisten/changed; add listen(int mask, Runnable), changed(int mask), masks SUBJECTS/BLOCKS/EXAMS/TASKS/ALL. changed() = ALL. Only Block/Subject/Exam writers pass a mask.
4. PlanTab.refresh(): skip rebuild when Store.version and the view state (style/day/filter) are unchanged.
5. Scene/Glow: stop loops on detach / not shown / window focus lost; resume when visible; skip invalidate() when not shown.
6. Ui.enter / Anim: only translation/alpha/scale; hardware layer only during the animation.

## TASK 2: Design tokens + copy unification
Files: Ui.java, Forms.java, Header.java, NavBar.java, res/values/colors.xml, res/values-night/colors.xml, PlanTab.java, WizardActivity.java, MoreTab.java, TasksTab.java (strings only).
1. Ui.T nested final class: spacing S1=4,S2=8,S3=12,S4=16,S5=24 (dp), text TITLE=22, BODY=16, NOTE=13 (sp), radii R_CARD=16, R_CHIP=999, R_BTN=12, MIN_TOUCH=48. Add Ui.sp only if missing.
2. Replace hard-coded dp/sizes with tokens ONLY in Ui, Forms, Header and the 4 tab files.
3. Single accent: Header uses R.color.accent (soft tint gradient) for all tabs.
4. Language: Levantine -> simple MSA in PlanTab, WizardActivity, MoreTab, TasksTab. Do not edit strings.xml entries used elsewhere.
5. Remove emoji in UI text in these files (use existing ic_* icons or delete).
6. Icon-only header buttons get contentDescription + setTooltipText in Arabic.

## DONE: Characters detail pass (RobotArt.java)
Refined all six timer characters with more precise detail: robot (panel seams, bolts, LEDs, glass glare, ear pods), cat (stripes, ringed tail, cheek fluff, paw pads), owl (feathered belly, facial discs, wing feathers, toes), bunny (fluffy tail, inner ears, teeth, foot pads), panda (shoulder band, muzzle, ear inner, pads), fox (cheek tufts, tail tip, chest point, ear fur). Only drawing code changed; states and animations untouched.

## DONE: Open daily study goal
Daily goal is no longer limited to 1-4 hour chips: Wizard step 1 and More tab now use a Forms.Stepper (15 to 1440 min, step 15) writing goal_min. Removed GOALS/GOAL arrays.

## DONE: StandBy consistency pass (StandByView.java)
All faces now share one content zone (below clock/date, above the task line) so nothing overflows or collides in landscape; art radius is computed from the available height. Shared caption (mode then subject) added to robot, analog, sand, plant and minimal faces, which had none or only part of it. Default accent unified to orange for ring, dial, robot, analog, sand (plant stays green). Task line moved to 95% height.

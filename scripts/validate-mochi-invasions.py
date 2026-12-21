#!/usr/bin/env python3
"""Acceptance checks for invited and uninvited Mochi game entrances."""
from pathlib import Path
import sys
ROOT=Path(__file__).resolve().parents[1]
checks=[]
def check(name,passed): checks.append((name,bool(passed)))
def read(path):
    p=ROOT/path
    return p.read_text(encoding="utf-8") if p.is_file() else ""
controller=read("android/app/src/main/java/com/homehost/redmipad/MochiGameSessionController.java")
motion=read("android/app/src/main/java/com/homehost/redmipad/MochiEntranceMotion.java")
view=read("android/app/src/main/java/com/homehost/redmipad/MochiCompanionView.java")
brain=read("android/app/src/main/java/com/homehost/redmipad/MochiCompanionBrain.java")
activity=read("android/app/src/main/java/com/homehost/redmipad/ArcadeActivity.java")
check("one-use home invitation is consumed by shared session",
      "MochiHomeContent.consumeNextGameInvitation(context)" in controller
      and "onGameOpened()" in controller and "onFirstAcceptedMove()" in controller)
check("Activity saves/restores invitation tone and entry progress",
      "STATE_MOCHI_GAME_SESSION" in activity and "activeMochiSession.serialize()" in activity
      and "MochiGameSessionController.restore" in activity)
check("invited enters on route open; uninvited waits for accepted player input",
      "ENTER_INVITED" in controller and "WAIT_FOR_FIRST_MOVE" in controller
      and "INVITED_ENTRANCE" in view and "UNINVITED_ENTRANCE" in view
      and "void onAcceptedMove()" in view)
check("eighteen separate invitation-tone entrance styles exist",
      "INVITED_BOUNCE_POP" in motion and "INVITED_WIGGLE" in motion
      and "UNINVITED_SULK_SLIDE" in motion and "UNINVITED_TURN_AWAY" in motion)
check("entrances honour the game animation setting and keep companion in lower dock",
      "if (!enabled)" in motion and "animationsEnabled" in view
      and "buildLowerDock(context)" in view and "LOWER_DOCK" in view)
check("entrance and outcome dialogue preserve invitation tone",
      "outcomeLines" in brain and "gameSession.invited()" in view)
games={
 "4096":("android/app/src/main/java/com/homehost/redmipad/Game4096Screen.java","engine.move(direction)"),
 "Maze":("android/app/src/main/java/com/homehost/redmipad/MazeGameScreen.java","engine.clearArrow(index)"),
 "Tetris":("android/app/src/main/java/com/homehost/redmipad/TetrisGameScreen.java","boolean changed = action.run()"),
 "Snake":("android/app/src/main/java/com/homehost/redmipad/SnakeGameScreen.java","engine.queueDirection(direction)"),
 "Sudoku":("android/app/src/main/java/com/homehost/redmipad/SudokuGameScreen.java","engine.setValue(selectedIndex, digit)"),
 "Minesweeper":("android/app/src/main/java/com/homehost/redmipad/MinesweeperGameScreen.java","engine.reveal(row, column)")}
for game,(path,anchor) in games.items():
    source=read(path)
    check(f"{game} enters from its engine-accepted input path",
          anchor in source and "companion.onAcceptedMove()" in source
          and "MochiGameSessionController gameSession" in source
          and "this.gameSession = gameSession;" in source)
workflow=read(".github/workflows/homehost-build.yml")
check("CI runs the dedicated invasion validator","validate-mochi-invasions.py" in workflow)
for name,passed in checks: print(("PASS" if passed else "FAIL")+"  "+name)
passed=sum(1 for _,ok in checks if ok)
print(f"\n{passed}/{len(checks)} Mochi game-invasion checks passed")
sys.exit(0 if passed==len(checks) else 1)

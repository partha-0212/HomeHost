package com.homehost.redmipad;

import java.util.Random;

/**
 * Offline, game-aware copy selection for Mochi.
 * Curated local copy is selected from game events; no model or network request is used.
 */
final class MochiCompanionBrain {
    enum Game { NUMBER_GARDEN, MAZE, TETRIS, SNAKE, SUDOKU, MINESWEEPER }

    enum Event {
        GAME_START, PROGRESS, SPAWN_TWO, SPAWN_FOUR, MERGE_SMALL, MERGE_LARGE,
        HIGH_TILE, BOARD_CROWDED, UNDO, NEW_BOARD, WIN, GAME_OVER, CONTINUE,
        PATH_FOUND, DEAD_END, NEAR_EXIT, EXIT_REACHED, ARROW_CLEARED, ARROW_BLOCKED, BOARD_OPENING,
        PIECE_LANDED, LINE_CLEAR, FOUR_LINE_CLEAR, STACK_HIGH, LEVEL_UP,
        FOOD_EATEN, SNAKE_LONG, WALL_DANGER, SPEED_UP,
        CORRECT_ENTRY, REGION_COMPLETE, FINAL_CELLS, HINT_USED, SOLVED,
        SAFE_REVEAL, NUMBER_CLUE, FLAG_PLACED, LAST_MINES, MINE_HIT, CLEARED
    }

    private MochiCompanionBrain() { }

    static String chooseLine(Game game, Event event, long value, Random random, String previous) {
        String[] choices = linesFor(game, event);
        Random source = random == null ? new Random() : random;
        int selected = source.nextInt(choices.length);
        if (choices.length > 1 && choices[selected].equals(previous)) {
            selected = (selected + 1 + source.nextInt(choices.length - 1)) % choices.length;
        }
        return choices[selected].replace("{value}", Long.toString(value));
    }

    static String[] linesForTest(Game game, Event event) {
        return linesFor(game, event).clone();
    }

    static boolean isHighPriority(Event event) {
        return event == Event.WIN || event == Event.GAME_OVER
                || event == Event.MERGE_LARGE || event == Event.HIGH_TILE
                || event == Event.EXIT_REACHED || event == Event.FOUR_LINE_CLEAR
                || event == Event.LEVEL_UP || event == Event.SOLVED
                || event == Event.CLEARED || event == Event.MINE_HIT;
    }

    private static String[] linesFor(Game game, Event event) {
        if (game == null || event == null) {
            return new String[]{"You're doing wonderfully. Keep going."};
        }
        switch (game) {
            case NUMBER_GARDEN:
                switch (event) {
                    case GAME_START: return new String[]{
                            "Two little seeds. I believe in your garden.",
                            "A fresh board and a clever human. Lovely combination.",
                            "Let's help these little numbers become something wonderful."
                    };
                    case SPAWN_TWO: return new String[]{
                            "A tiny 2 has joined the garden. Welcome, little seed.",
                            "Another little seed! There's room for it to grow.",
                            "A new two. Small beginnings are still beginnings."
                    };
                    case SPAWN_FOUR: return new String[]{
                            "A four already? Well, look who's lucky.",
                            "A 4 just arrived. Big things begin with little surprises.",
                            "Ooh, a four! The garden is being generous today."
                    };
                    case MERGE_SMALL: return new String[]{
                            "Look at those little tiles becoming something bigger.",
                            "A neat merge. Your instincts are looking lovely.",
                            "Two matched, one grew. You're getting the rhythm."
                    };
                    case MERGE_LARGE: return new String[]{
                            "That merge had some serious sparkle!",
                            "Look at that number bloom. Beautifully played.",
                            "A big merge! I knew your brain had a little magic."
                    };
                    case HIGH_TILE: return new String[]{
                            "A {value}! Now that's a proper garden milestone.",
                            "Look at those {value} tiles. You're growing something brilliant.",
                            "We're building toward {value}. The numbers are getting exciting."
                    };
                    case BOARD_CROWDED: return new String[]{
                            "It's getting cosy in here. Make a little room, clever one.",
                            "The garden is full of company. Let's find a path through.",
                            "A tight little board. Take a breath; you've got this."
                    };
                    case UNDO: return new String[]{
                            "One step back. No judgement from this tiny fox.",
                            "A little rewind is part of a clever plan.",
                            "No worries. Even brilliant gardeners prune a move."
                    };
                    case NEW_BOARD: return new String[]{
                            "Fresh tiles! Let's grow something brilliant.",
                            "A clean little garden. Your next clever idea starts here.",
                            "New board, same wonderful brain."
                    };
                    case WIN: return new String[]{
                            "4096! I knew you had a garden full of genius.",
                            "You grew the big one! I am doing the tiniest victory dance.",
                            "What a beautiful climb. You really did that!"
                    };
                    case GAME_OVER: return new String[]{
                            "No moves left. A fresh board is a fresh chance.",
                            "That garden is full. Your cleverness isn't.",
                            "A little pause, then another lovely attempt?"
                    };
                    case CONTINUE: return new String[]{
                            "Beyond 4096? You're fearless. Let's go!",
                            "The big tile was only the beginning. Look at you!",
                            "One more adventure. I am right here cheering."
                    };
                    case PROGRESS:
                    default: return new String[]{
                            "Every little move is making room for something lovely.",
                            "I see a plan taking shape. Keep trusting yourself.",
                            "Your next move might be the clever one."
                    };
                }
            case MAZE:
                switch (event) {
                    case GAME_START: return new String[]{
                            "A whole board of arrows. Let's clear a path together.",
                            "Only arrows with an open route can leave. Ready, clever one?",
                            "Let's find the first arrow with a little breathing room."
                    };
                    case ARROW_BLOCKED:
                    case DEAD_END: return new String[]{
                            "That arrow is waiting for the one in front to leave.",
                            "A little traffic jam. Try the arrow blocking its way.",
                            "This route is occupied for now. Another arrow may be ready."
                    };
                    case ARROW_CLEARED: return new String[]{
                            "One arrow out. A little more room to think.",
                            "Nicely spotted. That arrow had a clear way home.",
                            "Another arrow slipped away. You're reading the board beautifully."
                    };
                    case BOARD_OPENING: return new String[]{
                            "Look at all that space opening up!",
                            "The board is breathing again. You're doing wonderfully.",
                            "Half the arrows are gone. This is getting lovely."
                    };
                    case NEAR_EXIT: return new String[]{
                            "I think the exit is getting shy. We're close!",
                            "Just a little farther. Look at you finding the way.",
                            "That finish is practically waving at you."
                    };
                    case EXIT_REACHED: return new String[]{
                            "You found the way out! Brilliant navigation.",
                            "Maze mastered. I knew you had the map in your mind.",
                            "A perfect escape. Tiny Mochi, enormous applause!"
                    };
                    case PATH_FOUND:
                    case PROGRESS:
                    default: return new String[]{
                            "That route looks promising. Nicely spotted.",
                            "One more clever turn. I believe in you.",
                            "You're reading this maze like a little story."
                    };
                }
            case TETRIS:
                switch (event) {
                    case GAME_START: return new String[]{
                            "Ready for falling blocks? Your timing looks excellent.",
                            "Let's make those little shapes behave.",
                            "A clear board and a clever mind. Let's stack up a win."
                    };
                    case FOUR_LINE_CLEAR: return new String[]{
                            "Four lines at once! That was wonderfully tidy.",
                            "A Tetris! I nearly dropped my tiny paws.",
                            "What a clear. You're playing on another level."
                    };
                    case LINE_CLEAR: return new String[]{
                            "A clean line! That felt so satisfying.",
                            "You made space like it was nothing. Lovely.",
                            "That row disappeared beautifully."
                    };
                    case STACK_HIGH: return new String[]{
                            "The stack is climbing. A calm move can save the day.",
                            "A little breathing room would look nice down there.",
                            "Steady now. You've handled trickier shapes than this."
                    };
                    case LEVEL_UP: return new String[]{
                            "A new level! Your reflexes are showing off.",
                            "Things are speeding up and you're still shining.",
                            "Look at you keeping your cool under pressure."
                    };
                    case PIECE_LANDED:
                    case PROGRESS:
                    default: return new String[]{
                            "That piece found its home. Nicely placed.",
                            "A tidy fit. Your spatial sense is lovely.",
                            "One shape at a time. You're doing great."
                    };
                }
            case SNAKE:
                switch (event) {
                    case GAME_START: return new String[]{
                            "Let's take this little noodle for a lovely walk.",
                            "A fresh path, a tiny snake and your brilliant reflexes.",
                            "I'll cheer. You steer. Ready?"
                    };
                    case FOOD_EATEN: return new String[]{
                            "Snack secured! That was a tasty little turn.",
                            "Nom nom! Your timing is adorable.",
                            "Another bite. This noodle is thriving."
                    };
                    case SNAKE_LONG: return new String[]{
                            "Look how long you've grown. So much noodle!",
                            "That tail is getting impressive. Keep it safe.",
                            "A very distinguished noodle, guided by a genius."
                    };
                    case WALL_DANGER: return new String[]{
                            "Careful near the edge, lovely. You've got room to turn.",
                            "The wall is close. A gentle turn might be perfect.",
                            "Tiny reminder: give that edge a little space."
                    };
                    case SPEED_UP: return new String[]{
                            "Things are getting quicker. Your focus is wonderful.",
                            "A little faster now. Breathe and trust your hands.",
                            "Look at you keeping up with that speedy noodle."
                    };
                    case PROGRESS:
                    default: return new String[]{
                            "Smooth steering. Your reflexes are lovely.",
                            "Nice path. I like the way you think ahead.",
                            "Every turn is looking more confident."
                    };
                }
            case SUDOKU:
                switch (event) {
                    case GAME_START: return new String[]{
                            "A fresh grid. Your pattern-spotting is going to shine.",
                            "Nine little squares across. One very clever solver.",
                            "Let's give these numbers a little order."
                    };
                    case CORRECT_ENTRY: return new String[]{
                            "That number belongs there. Nicely reasoned.",
                            "A confident placement. Your logic is lovely.",
                            "One more square solved by that clever brain."
                    };
                    case REGION_COMPLETE: return new String[]{
                            "A whole region complete! Beautifully organised.",
                            "That box is done. Your patience is paying off.",
                            "A tidy little section. Look at your progress!"
                    };
                    case FINAL_CELLS: return new String[]{
                            "Only a few squares left. You're so close.",
                            "The finish is taking shape. Keep that lovely focus.",
                            "Almost there. Every clue has been leading you here."
                    };
                    case HINT_USED: return new String[]{
                            "A little nudge is just another way to learn.",
                            "No shame in a hint. Clever minds stay curious.",
                            "Let's use that clue and keep your rhythm."
                    };
                    case SOLVED: return new String[]{
                            "Puzzle solved! That was a beautiful bit of logic.",
                            "Every row in place. I am ridiculously proud of you.",
                            "A perfect grid. Your brain deserves a tiny crown."
                    };
                    case PROGRESS:
                    default: return new String[]{
                            "Slow and thoughtful. That's how lovely logic happens.",
                            "I like how carefully you're reading the grid.",
                            "Your patience is doing very clever things."
                    };
                }
            case MINESWEEPER:
                switch (event) {
                    case GAME_START: return new String[]{
                            "A quiet little field. Trust the clues, clever one.",
                            "Let's uncover this carefully. I believe in your logic.",
                            "One square at a time. You've got a sharp eye."
                    };
                    case SAFE_REVEAL: return new String[]{
                            "Safe and sound! A lovely little discovery.",
                            "That square was kind to us. Nicely reasoned.",
                            "A safe reveal. Your instincts are sparkling."
                    };
                    case NUMBER_CLUE: return new String[]{
                            "That number is telling us a useful little secret.",
                            "A clue, not a threat. You're reading it beautifully.",
                            "Look at that information. Your next move can be clever."
                    };
                    case FLAG_PLACED: return new String[]{
                            "Marked carefully. I admire that cautious brain.",
                            "A flag in the right place feels rather satisfying.",
                            "Good deduction. Let's keep our eyes open."
                    };
                    case LAST_MINES: return new String[]{
                            "Only a few hidden squares left. Almost there.",
                            "The field is nearly clear. Lovely work so far.",
                            "Your careful choices are bringing us close."
                    };
                    case MINE_HIT: return new String[]{
                            "A surprise square. No worries; now we know more.",
                            "Oopsie. Even careful explorers meet surprises.",
                            "That was unlucky, not un-clever. Ready for another?"
                    };
                    case CLEARED: return new String[]{
                            "Field cleared! Your logic is absolutely sparkling.",
                            "Every safe square found. What a clever explorer.",
                            "You did it! Tiny Mochi is celebrating quietly."
                    };
                    case PROGRESS:
                    default: return new String[]{
                            "A thoughtful reveal. I like your careful approach.",
                            "Clues are adding up. Your reasoning looks lovely.",
                            "One little discovery at a time."
                    };
                }
            default:
                return new String[]{"You're doing wonderfully. Keep going."};
        }
    }
}

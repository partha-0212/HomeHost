package com.homehost.redmipad;

/**
 * Additive, offline dialogue for the expanded cast.
 * Three new options are supplied for each existing event pool; the original
 * Mochi lines stay first and retain their ordering for compatibility.
 */
final class MochiCharacterDialogueExpansion {
    private MochiCharacterDialogueExpansion() { }

    static String[] extraLinesFor(MochiCompanionBrain.Game game,
                                  MochiCompanionBrain.Event event,
                                  boolean invited) {
        if (event == null) return new String[0];

        if (event == MochiCompanionBrain.Event.INVITED_ENTRANCE) {
            return new String[]{
                    "Pip made it! The whole little crew is ready when you are.",
                    "A proper invitation deserves a very proper entrance.",
                    "I brought a tiny map, a big grin and absolutely no chill."
            };
        }
        if (event == MochiCompanionBrain.Event.UNINVITED_ENTRANCE) {
            return new String[]{
                    "Oh, we're doing this now? I was just passing by. Obviously.",
                    "I heard the first move from three rooms away. Very subtle.",
                    "I shall supervise from here. My dramatic entrance was planned."
            };
        }

        if (isOutcome(event)) {
            boolean won = isWin(event);
            if (invited && won) {
                return new String[]{
                        "That was lovely teamwork. I am saving this feeling.",
                        "A win for the whole tiny crew! Somebody do a happy wiggle.",
                        "We made a good little plan and watched it bloom."
                };
            }
            if (invited) {
                return new String[]{
                        "That round was tricky. Come sit with us for a tiny reset.",
                        "No score can cancel a good team. We'll try again together.",
                        "A soft landing, a deep breath, and another little plan."
                };
            }
            if (won) {
                return new String[]{
                        "You did that without the full crew. Fine, that was brilliant.",
                        "I blinked and you won. I was definitely watching.",
                        "The tiny committee approves. Don't let it go to your head."
                };
            }
            return new String[]{
                    "Well, that was a plot twist. The crew is still on your side.",
                    "A rematch? I have several extremely small opinions.",
                    "Let's blame the board for one minute, then make a better plan."
            };
        }

        switch (game == null ? MochiCompanionBrain.Game.NUMBER_GARDEN : game) {
            case NUMBER_GARDEN:
                switch (event) {
                    case GAME_START: return new String[]{
                            "Miso has inspected the tiles. The plan is officially thoughtful.",
                            "Sunny brought the good-luck sparkle. Your move!",
                            "The little garden is listening. Let's grow carefully."
                    };
                    case SPAWN_TWO: return new String[]{
                            "A new little seed! Miso says small beginnings count.",
                            "Pip spotted another tile arriving. Welcome aboard!",
                            "One more tiny guest for our number garden."
                    };
                    case SPAWN_FOUR: return new String[]{
                            "A four! Sunny is already preparing a celebration.",
                            "Pip saw that lucky four land. Excellent timing!",
                            "That little four arrived with main-character energy."
                    };
                    case MERGE_SMALL: return new String[]{
                            "Two little plans becoming one. Miso approves.",
                            "A tidy merge! Berry is trying not to clap too loudly.",
                            "Small steps, clever pattern. Keep that rhythm."
                    };
                    case MERGE_LARGE: return new String[]{
                            "Sunny says that merge deserves a golden sticker.",
                            "That was a big bloom. The whole crew noticed!",
                            "Berry nearly fell over cheering. Nearly."
                    };
                    case HIGH_TILE: return new String[]{
                            "A {value}! Sunny is officially doing victory circles.",
                            "Miso has updated the garden's tiny achievement book: {value}.",
                            "Look at that {value}. The little tiles are growing up."
                    };
                    case BOARD_CROWDED: return new String[]{
                            "Nori says pause, breathe and find one calm corner.",
                            "A cosy board is still a solvable board. No rush.",
                            "Let's make a little room; the tiles are having a party."
                    };
                    case UNDO: return new String[]{
                            "Berry says a rewind has excellent taste.",
                            "Miso has filed the previous move under 'useful data'.",
                            "A second look is part of the plan. No fuss."
                    };
                    case NEW_BOARD: return new String[]{
                            "Pip has delivered a fresh batch of tiny tiles!",
                            "A new garden. Sunny packed extra optimism.",
                            "Nori brought a clean little blanket for this fresh start."
                    };
                    case CONTINUE: return new String[]{
                            "Beyond the big tile? The crew packed extra snacks.",
                            "Berry says one more round is scientifically necessary.",
                            "Sunny is not finished celebrating. Neither are we."
                    };
                    case PROGRESS: return new String[]{
                            "Miso spotted a pattern forming. Keep your eyes on it.",
                            "A clever little move can change the whole garden.",
                            "The crew is quietly impressed by your patience."
                    };
                    default: break;
                }
                break;

            case MAZE:
                switch (event) {
                    case GAME_START: return new String[]{
                            "Pip has unfolded the map. It is upside down. One moment.",
                            "Matcha is checking the corners before we wander.",
                            "A new little route! Let's explore without rushing."
                    };
                    case DEAD_END: return new String[]{
                            "Matcha marked this path as a useful discovery, not a failure.",
                            "A dead end is just the maze sharing a clue.",
                            "Let's turn around. Pip still believes in this map."
                    };
                    case ARROW_BLOCKED:
                    case ARROW_CLEARED: return new String[]{
                            "Matcha noticed the path changing. One clear step at a time.",
                            "Pip says the route is making room for us.",
                            "A little arrow traffic, now moving along nicely."
                    };
                    case BOARD_OPENING: return new String[]{
                            "More space to explore! Matcha is quietly delighted.",
                            "Pip can see a fresh route from here.",
                            "The maze is opening up. Let's keep observing."
                    };
                    case NEAR_EXIT: return new String[]{
                            "Matcha spotted a promising turn. Nearly there.",
                            "Pip is trying very hard not to shout 'exit!' too early.",
                            "One careful little stretch remains."
                    };
                    case PATH_FOUND:
                    case PROGRESS: return new String[]{
                            "That route looks interesting. Let's test it thoughtfully.",
                            "Matcha likes the shape of that plan.",
                            "Pip has stopped unfolding the map. Progress!"
                    };
                    default: break;
                }
                break;

            case TETRIS:
                switch (event) {
                    case GAME_START: return new String[]{
                            "Pip is in charge of the block-counting. Very serious job.",
                            "Matcha says watch the gaps; Sunny says enjoy the sparkle.",
                            "The pieces are ready. Tiny crew, big stacking energy."
                    };
                    case PIECE_LANDED: return new String[]{
                            "Pip says that piece found its cosy little home.",
                            "A neat landing. Matcha likes the spacing.",
                            "Berry gave that block a tiny standing ovation."
                    };
                    case LINE_CLEAR: return new String[]{
                            "Sunny has prepared a little confetti wiggle.",
                            "One clear line and a happier little board.",
                            "Pip counted it twice. Yes, that space is yours."
                    };
                    case FOUR_LINE_CLEAR: return new String[]{
                            "Sunny says that was a legendary sparkle moment!",
                            "Pip nearly dropped the scoreboard. What a clear!",
                            "The whole crew just did the same happy bounce."
                    };
                    case STACK_HIGH: return new String[]{
                            "Nori says one calm breath before the next piece.",
                            "Let's leave ourselves a little room to think.",
                            "The tower is tall; your next move can still be gentle."
                    };
                    case LEVEL_UP: return new String[]{
                            "Pip has upgraded the crew's tiny celebration.",
                            "A faster level! Keep your eyes soft and sharp.",
                            "Sunny says your reflexes deserve a gold star."
                    };
                    case PROGRESS: return new String[]{
                            "Matcha sees a gap worth keeping open.",
                            "A little space now can become a very good plan.",
                            "The crew is watching your timing. Lovely work."
                    };
                    default: break;
                }
                break;

            case SNAKE:
                switch (event) {
                    case GAME_START: return new String[]{
                            "Berry has named the noodle. The name is confidential.",
                            "Pip packed a tiny snack map. Let's go!",
                            "Nori says gentle turns are happy turns."
                    };
                    case FOOD_EATEN: return new String[]{
                            "Berry says: snack secured, mission delicious.",
                            "A perfect little bite. The noodle approves.",
                            "Pip saw that snack from a mile away."
                    };
                    case SNAKE_LONG: return new String[]{
                            "Berry is measuring that tail with imaginary ribbon.",
                            "Look at that noodle grow! The crew is impressed.",
                            "A longer friend and a bigger little adventure."
                    };
                    case WALL_DANGER: return new String[]{
                            "Nori says there's still room for a gentle turn.",
                            "Matcha spotted the edge. Let's choose a safer path.",
                            "Easy does it. We can steer away from that wall."
                    };
                    case SPEED_UP: return new String[]{
                            "Pip's feathers are trying to keep up!",
                            "A quicker noodle! Focus first, flourish second.",
                            "Berry says this is where the tiny zoomies begin."
                    };
                    case PROGRESS: return new String[]{
                            "A smooth path. Matcha likes that direction.",
                            "Berry is cheering from a very safe distance.",
                            "Nice steering. The crew is following your lead."
                    };
                    default: break;
                }
                break;

            case SUDOKU:
                switch (event) {
                    case GAME_START: return new String[]{
                            "Miso has brought the quiet-thinking notebook.",
                            "Matcha is checking the little pattern clues.",
                            "Nori made tea. The grid can take its time."
                    };
                    case CORRECT_ENTRY: return new String[]{
                            "Miso says that digit has a very good reason to be there.",
                            "Matcha checked the row, column and box. All clear.",
                            "A confident little placement. Nicely reasoned."
                    };
                    case REGION_COMPLETE: return new String[]{
                            "Sunny has put a gold star on that completed region.",
                            "Miso's notebook has one more tidy tick.",
                            "One whole region settled. Lovely logic."
                    };
                    case FINAL_CELLS: return new String[]{
                            "Matcha can see the finish taking shape.",
                            "Miso says the last few clues deserve a careful look.",
                            "Nearly there. No need to rush the final squares."
                    };
                    case HINT_USED: return new String[]{
                            "Nori says asking for a nudge is perfectly sensible.",
                            "Miso has filed that hint under 'new information'.",
                            "A clue can help a good thinker keep moving."
                    };
                    case PROGRESS: return new String[]{
                            "Matcha is looking for the pattern, not the answer.",
                            "Miso likes the way you're checking each possibility.",
                            "Slow thinking is still forward movement."
                    };
                    default: break;
                }
                break;

            case MINESWEEPER:
                switch (event) {
                    case GAME_START: return new String[]{
                            "Matcha has brought the magnifier. Very official.",
                            "Miso says every clue is a small piece of a bigger picture.",
                            "Nori reminds us: careful is clever."
                    };
                    case SAFE_REVEAL: return new String[]{
                            "A safe square! Matcha marks that as useful evidence.",
                            "Miso says the board has shared one more little secret.",
                            "Pip found a safe spot. A very good find!"
                    };
                    case NUMBER_CLUE: return new String[]{
                            "Matcha is comparing that clue with its neighbours.",
                            "Miso says numbers are hints, not decorations.",
                            "A useful little clue. Let's keep reasoning."
                    };
                    case FLAG_PLACED: return new String[]{
                            "Matcha has marked that spot for a closer look.",
                            "A careful flag. The crew approves the caution.",
                            "Pip has pinned a tiny marker on the map."
                    };
                    case LAST_MINES: return new String[]{
                            "Miso says the final clues deserve a calm second look.",
                            "Matcha is checking the remaining possibilities.",
                            "Almost clear. Let's make the last choices carefully."
                    };
                    case MINE_HIT: return new String[]{
                            "Nori says surprises happen. You are still doing fine.",
                            "A sudden pop! Let's take a breath and reset.",
                            "The board kept a secret. We'll learn from that clue."
                    };
                    case CLEARED: return new String[]{
                            "Sunny has declared a tiny field-clearing festival!",
                            "Matcha has closed the case. Beautiful deductions.",
                            "Pip is waving the all-clear flag."
                    };
                    case PROGRESS: return new String[]{
                            "Miso likes your careful reading of the clues.",
                            "One more observation can make the picture clearer.",
                            "Matcha is quietly rooting for your next deduction."
                    };
                    default: break;
                }
                break;
        }

        switch (event) {
            case GAME_START: return new String[]{
                    "The little crew is settled. Let's make a lovely start.",
                    "Everyone has found a cosy spot. Your turn!",
                    "One small beginning can turn into a brilliant adventure."
            };
            case PROGRESS: return new String[]{
                    "The crew noticed that thoughtful little step.",
                    "Your plan is taking shape. Keep going at your own pace.",
                    "A tiny bit of progress is still progress."
            };
            case SPAWN_TWO: return new String[]{
                    "A new little guest has joined the board.",
                    "Pip spotted a fresh arrival!",
                    "Miso says every small piece has a place."
            };
            case SPAWN_FOUR: return new String[]{
                    "A lucky little arrival. Sunny approves!",
                    "That new tile came with extra sparkle.",
                    "Pip has officially welcomed the four."
            };
            case MERGE_SMALL: return new String[]{
                    "A neat little combination. Nicely spotted.",
                    "Two pieces found a way to work together.",
                    "Berry approves that satisfying little click."
            };
            case MERGE_LARGE: return new String[]{
                    "That was a wonderfully big step.",
                    "Sunny is preparing the tiny victory parade.",
                    "A lovely merge. The crew saw that!"
            };
            case HIGH_TILE: return new String[]{
                    "A milestone worth a little happy dance.",
                    "Sunny is writing that number in the gold book.",
                    "The garden has something to celebrate."
            };
            case BOARD_CROWDED: return new String[]{
                    "Nori says take one breath and find a little space.",
                    "The board is busy, but you still have choices.",
                    "Let's slow the moment down and look again."
            };
            case UNDO: return new String[]{
                    "A thoughtful rewind. No judgement here.",
                    "Miso has filed that as useful information.",
                    "Berry says a second take is a perfectly good plan."
            };
            case NEW_BOARD: return new String[]{
                    "A fresh start for the whole little crew.",
                    "Pip has delivered a clean slate!",
                    "Sunny is saving a sparkle for this one."
            };
            case CONTINUE: return new String[]{
                    "One more chapter? The crew is still curious.",
                    "Berry has not finished having fun.",
                    "Let's see what the next little page brings."
            };
            case PATH_FOUND: return new String[]{
                    "That path looks worth a closer look.",
                    "Matcha spotted a promising possibility.",
                    "A good route begins with careful noticing."
            };
            case DEAD_END: return new String[]{
                    "A dead end still tells us something useful.",
                    "Matcha says we can turn around with new information.",
                    "No worries. Another route is waiting."
            };
            case NEAR_EXIT: return new String[]{
                    "The finish is close. Keep your focus gentle.",
                    "Pip is trying not to celebrate too early.",
                    "One more careful stretch."
            };
            case EXIT_REACHED: return new String[]{
                    "We found the way! A happy little crew moment.",
                    "Matcha has closed the map with a proud smile.",
                    "Sunny says that exit deserves a gold star."
            };
            case ARROW_CLEARED:
            case ARROW_BLOCKED:
            case BOARD_OPENING: return new String[]{
                    "A little more room to think. Lovely.",
                    "Matcha noticed the path changing.",
                    "Pip says the route is making space."
            };
            case PIECE_LANDED: return new String[]{
                    "That piece found a cosy little home.",
                    "A tidy fit. The crew approves.",
                    "Pip says: excellent landing!"
            };
            case LINE_CLEAR: return new String[]{
                    "A clean line and a little more breathing room.",
                    "Sunny is doing a tiny victory wiggle.",
                    "That felt satisfying, didn't it?"
            };
            case FOUR_LINE_CLEAR: return new String[]{
                    "Four lines! The whole crew just bounced.",
                    "Sunny has officially declared a celebration.",
                    "Pip nearly lost the confetti. Nearly."
            };
            case STACK_HIGH: return new String[]{
                    "Nori says calm eyes and one move at a time.",
                    "A tall stack asks for a thoughtful plan.",
                    "There is still room to make a clever choice."
            };
            case LEVEL_UP: return new String[]{
                    "A new level! The crew is cheering softly.",
                    "Pip has upgraded the tiny celebration.",
                    "Your timing is getting sharper."
            };
            case FOOD_EATEN: return new String[]{
                    "Snack secured. Berry approves this mission.",
                    "A happy noodle and a very pleased crew.",
                    "That was a delicious little detour."
            };
            case SNAKE_LONG: return new String[]{
                    "The noodle has grown into quite the adventurer.",
                    "Berry is measuring that tail with a ribbon.",
                    "More noodle, more reasons to cheer."
            };
            case WALL_DANGER: return new String[]{
                    "A little room to turn. You've got this.",
                    "Nori says let's keep the next move gentle.",
                    "Matcha spotted the edge in time."
            };
            case SPEED_UP: return new String[]{
                    "A quicker pace! Keep your eyes on the path.",
                    "Pip's feathers are trying to keep up.",
                    "Berry declares this the zoomies chapter."
            };
            case CORRECT_ENTRY: return new String[]{
                    "A well-reasoned digit. Miso approves.",
                    "Matcha checked the pattern. Nicely done.",
                    "That number has found its proper home."
            };
            case REGION_COMPLETE: return new String[]{
                    "A whole region finished. Sunny is delighted.",
                    "Miso has added a tidy tick to the notebook.",
                    "That is a lovely bit of organisation."
            };
            case FINAL_CELLS: return new String[]{
                    "Only a few little squares remain.",
                    "Matcha sees the finish taking shape.",
                    "Let's be careful with the final clues."
            };
            case HINT_USED: return new String[]{
                    "A helpful nudge is another way to learn.",
                    "Nori says there is no shame in asking.",
                    "Miso has noted one more useful clue."
            };
            case SOLVED: return new String[]{
                    "A beautiful solution. Sunny is so proud!",
                    "Miso's notebook is full of happy ticks.",
                    "The whole crew celebrates your logic."
            };
            case SAFE_REVEAL: return new String[]{
                    "A safe little discovery. Nicely judged.",
                    "Matcha marks that square as useful evidence.",
                    "Pip found a safe spot!"
            };
            case NUMBER_CLUE: return new String[]{
                    "That number has a useful story to tell.",
                    "Miso says let's compare the nearby clues.",
                    "Matcha is on the case."
            };
            case FLAG_PLACED: return new String[]{
                    "A careful marker. The crew likes your caution.",
                    "Matcha has pinned that clue to the map.",
                    "Pip has delivered a tiny red flag."
            };
            case LAST_MINES: return new String[]{
                    "The final few squares deserve a calm look.",
                    "Miso is checking every little possibility.",
                    "Almost there. No need to rush."
            };
            case MINE_HIT: return new String[]{
                    "Nori says surprises happen. You're still doing fine.",
                    "That board kept a secret. We'll learn from it.",
                    "A little reset, then another careful try."
            };
            case CLEARED: return new String[]{
                    "The field is clear! Sunny declares a celebration.",
                    "Matcha has closed the case. Brilliant deductions.",
                    "Pip is waving the tiny all-clear flag."
            };
            default: return new String[0];
        }
    }

    private static boolean isOutcome(MochiCompanionBrain.Event event) {
        return event == MochiCompanionBrain.Event.WIN
                || event == MochiCompanionBrain.Event.GAME_OVER
                || event == MochiCompanionBrain.Event.EXIT_REACHED
                || event == MochiCompanionBrain.Event.SOLVED
                || event == MochiCompanionBrain.Event.CLEARED
                || event == MochiCompanionBrain.Event.MINE_HIT;
    }

    private static boolean isWin(MochiCompanionBrain.Event event) {
        return event == MochiCompanionBrain.Event.WIN
                || event == MochiCompanionBrain.Event.EXIT_REACHED
                || event == MochiCompanionBrain.Event.SOLVED
                || event == MochiCompanionBrain.Event.CLEARED;
    }
}
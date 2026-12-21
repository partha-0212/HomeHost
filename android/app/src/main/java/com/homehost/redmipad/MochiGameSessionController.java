package com.homehost.redmipad;

import android.content.Context;
import java.util.Random;

/** One invitation decision and one entrance lifecycle for a single native game route. */
final class MochiGameSessionController {
    private static final String VERSION = "MGS1";
    static final int VARIATIONS_PER_TONE = 9;
    enum OpenResult { ENTER_INVITED, WAIT_FOR_FIRST_MOVE, SHOW_RESTORED }

    private final MochiCompanionBrain.Game game;
    private final boolean invited;
    private final int variation;
    private boolean opened;
    private boolean entered;

    private MochiGameSessionController(MochiCompanionBrain.Game game, boolean invited,
                                       int variation, boolean opened, boolean entered) {
        if (game == null) throw new IllegalArgumentException("game is required");
        if (variation < 0 || variation >= VARIATIONS_PER_TONE) throw new IllegalArgumentException("invalid entrance variation");
        this.game = game; this.invited = invited; this.variation = variation;
        this.opened = opened; this.entered = entered;
    }

    static MochiGameSessionController begin(Context context, MochiCompanionBrain.Game game) {
        return new MochiGameSessionController(game,
                MochiHomeContent.consumeNextGameInvitation(context),
                new Random().nextInt(VARIATIONS_PER_TONE), false, false);
    }

    static MochiGameSessionController createForTest(MochiCompanionBrain.Game game, boolean invited, int variation) {
        return new MochiGameSessionController(game, invited, variation, false, false);
    }

    static MochiGameSessionController restore(MochiCompanionBrain.Game expected, String encoded) {
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            String[] fields = encoded.split("\\|", -1);
            if (fields.length != 6 || !VERSION.equals(fields[0])) return null;
            MochiCompanionBrain.Game game = MochiCompanionBrain.Game.valueOf(fields[1]);
            if (game != expected) return null;
            return new MochiGameSessionController(game, "1".equals(fields[2]),
                    Integer.parseInt(fields[3]), "1".equals(fields[4]), "1".equals(fields[5]));
        } catch (RuntimeException ignored) { return null; }
    }

    OpenResult onGameOpened() {
        if (entered) return OpenResult.SHOW_RESTORED;
        if (opened) return OpenResult.WAIT_FOR_FIRST_MOVE;
        opened = true;
        if (invited) { entered = true; return OpenResult.ENTER_INVITED; }
        return OpenResult.WAIT_FOR_FIRST_MOVE;
    }

    /** Call only after an engine accepts a state-changing player action. */
    boolean onFirstAcceptedMove() {
        if (entered) return false;
        opened = true; entered = true; return true;
    }

    MochiCompanionBrain.Game game() { return game; }
    boolean invited() { return invited; }
    boolean entered() { return entered; }
    int variation() { return variation; }
    MochiEntranceMotion.Style entranceStyle() { return MochiEntranceMotion.style(invited, variation); }

    String serialize() {
        return VERSION + "|" + game.name() + "|" + (invited ? "1" : "0")
                + "|" + variation + "|" + (opened ? "1" : "0") + "|" + (entered ? "1" : "0");
    }
}

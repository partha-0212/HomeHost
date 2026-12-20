package com.homehost.redmipad;

/** Board-relative companion sizing and responsive placement rules. */
final class MochiCompanionSizing {
    static final int BOARD_RATIO_PERCENT = 25;
    static final int MIN_AVATAR_DP = 64;
    static final int MAX_AVATAR_DP = 120;
    static final int RAIL_GAP_DP = 12;

    private MochiCompanionSizing() { }

    static int avatarSizeDp(int boardShortSideDp) {
        if (boardShortSideDp <= 0) {
            throw new IllegalArgumentException("Board size must be positive.");
        }
        int proportional = Math.round(boardShortSideDp * BOARD_RATIO_PERCENT / 100f);
        return Math.max(MIN_AVATAR_DP, Math.min(MAX_AVATAR_DP, proportional));
    }

    static boolean useSideRail(int screenWidthDp, int pageWidthDp, int boardSizeDp) {
        int avatar = avatarSizeDp(boardSizeDp);
        return screenWidthDp >= 720
                && pageWidthDp >= boardSizeDp + avatar + RAIL_GAP_DP;
    }

    static int sideRailWidthDp(int pageWidthDp, int boardSizeDp) {
        return Math.max(0, pageWidthDp - boardSizeDp - RAIL_GAP_DP);
    }
}

package com.peachice.whitedragon;

/** Menus are independent UI overlays, not a drag or a full-screen game.
 * The caller still suppresses new ambient invitations while a menu is open. */
final class MenuMotionPolicy {
    private MenuMotionPolicy(){}
    static boolean held(boolean touching,boolean escapeDrag,boolean menu){return touching||escapeDrag;}
    static boolean pauseTask(boolean touching,boolean menu){return touching;}
    static boolean routineSpeech(boolean menu){return !menu;}
}

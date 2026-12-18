package sts1portrait;

import basemod.ReflectionHacks;
import com.badlogic.gdx.Gdx;
import com.evacipated.cardcrawl.modthespire.lib.SpireInstrumentPatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePrefixPatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePostfixPatch;
import com.evacipated.cardcrawl.modthespire.lib.SpireReturn;
import com.megacrit.cardcrawl.cards.AbstractCard;
import com.megacrit.cardcrawl.characters.AbstractPlayer;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.helpers.Hitbox;
import com.megacrit.cardcrawl.helpers.controller.CInputHelper;
import com.megacrit.cardcrawl.helpers.input.InputHelper;
import com.megacrit.cardcrawl.helpers.input.ScrollInputProcessor;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import javassist.CannotCompileException;
import javassist.expr.ExprEditor;
import javassist.expr.FieldAccess;
import javassist.expr.MethodCall;

public final class PortraitInput {
    private static boolean pressed, released, deferredRelease, heldTargetFrame;
    private static int pressX, pressY, releaseX, releaseY;

    private PortraitInput() {}

    private static void position(int x, int y) {
        InputHelper.mX = PortraitDesktopViewport.inputX(x);
        InputHelper.mY = Settings.HEIGHT - PortraitDesktopViewport.inputY(y);
    }

    // Use the event positions, even when a whole gesture arrives between two input polls.
    @SpirePatch(clz = ScrollInputProcessor.class, method = "touchDown",
            paramtypez = {int.class, int.class, int.class, int.class})
    public static class Press {
        @SpirePrefixPatch
        public static void before(ScrollInputProcessor __instance, int __0, int __1, int __2, int __3) {
            if (!PortraitViewport.active() || __2 != 0 || __3 != 0) return;
            pressed = true;
            pressX = __0;
            pressY = __1;
        }
    }

    @SpirePatch(clz = ScrollInputProcessor.class, method = "touchUp",
            paramtypez = {int.class, int.class, int.class, int.class})
    public static class Release {
        @SpirePrefixPatch
        public static void before(ScrollInputProcessor __instance, int __0, int __1, int __2, int __3) {
            if (!PortraitViewport.active() || __2 != 0 || __3 != 0) return;
            released = true;
            releaseX = __0;
            releaseY = __1;
        }
    }

    public static void afterSample() {
        if (!PortraitViewport.active() || Settings.isControllerMode) {
            pressed = released = deferredRelease = heldTargetFrame = false;
            return;
        }
        if (pressed && InputHelper.justClickedLeft) position(pressX, pressY);
        if (InputHelper.justClickedLeft && (released || InputHelper.justReleasedClickLeft
                || InputHelper.touchUp || !InputHelper.isMouseDown)) {
            if (!released) sampleRelease();
            // Hitboxes must see the press before the release.
            InputHelper.justReleasedClickLeft = false;
            InputHelper.isMouseDown = true;
            deferredRelease = true;
            heldTargetFrame = false;
        } else if (deferredRelease || InputHelper.justReleasedClickLeft) {
            if (deferredRelease || released) position(releaseX, releaseY);
            if (!heldTargetFrame && needsTargetFrame()) {
                if (!deferredRelease && !released) sampleRelease();
                deferredRelease = heldTargetFrame = true;
                InputHelper.justReleasedClickLeft = false;
                InputHelper.isMouseDown = true;
            } else {
                deferredRelease = heldTargetFrame = false;
                InputHelper.justReleasedClickLeft = true;
                InputHelper.isMouseDown = false;
                InputHelper.touchUp = false;
            }
        }
        pressed = released = false;
    }

    private static void sampleRelease() {
        releaseX = Gdx.input.getX();
        releaseY = Gdx.input.getY();
    }

    private static boolean needsTargetFrame() {
        AbstractPlayer player = AbstractDungeon.player;
        if (player == null || !PortraitBattle.playingHand(player.hand) || !player.isDraggingCard
                || player.inSingleTargetMode || player.hoveredCard == null || ReflectionHacks.<Boolean>getPrivate(player, AbstractPlayer.class, "isUsingClickDragControl")) return false;
        AbstractCard.CardTarget target = player.hoveredCard.target;
        return (target == AbstractCard.CardTarget.ENEMY || target == AbstractCard.CardTarget.SELF_AND_ENEMY)
                && InputHelper.mY > 350f * PortraitBattle.dropZoneScale(player, Settings.scale, 350f);
    }

    // Some virtual controllers deliver CInputAction events without a LibGDX controller object.
    @SpirePatch(clz = InputHelper.class, method = "updateLast", paramtypez = {})
    public static class ControllerFrameEnd {
        @SpirePostfixPatch
        public static void after() {
            if (PortraitViewport.active() && Settings.isControllerMode && CInputHelper.controller == null) {
                CInputHelper.updateLast();
            }
        }
    }

    @SpirePatch(clz = InputHelper.class, method = "leaveControllerMode", paramtypez = {})
    public static class LeaveController {
        @SpireInstrumentPatch
        public static ExprEditor instrument() {
            return new ExprEditor() {
                @Override
                public void edit(MethodCall call) throws CannotCompileException {
                    if (AbstractPlayer.class.getName().equals(call.getClassName()) && "releaseCard".equals(call.getMethodName())) {
                        call.replace("{ boolean click = com.megacrit.cardcrawl.helpers.input.InputHelper.justClickedLeft;"
                                + " boolean held = com.megacrit.cardcrawl.helpers.input.InputHelper.isMouseDown;"
                                + " $proceed($$); if (sts1portrait.PortraitViewport.active()) {"
                                + " $0.isInKeyboardMode = false; $0.inspectMode = false; $0.inspectHb = null; $0.toHover = null;"
                                + " com.megacrit.cardcrawl.helpers.input.InputHelper.justClickedLeft = click;"
                                + " com.megacrit.cardcrawl.helpers.input.InputHelper.isMouseDown = held; } }");
                    }
                }
            };
        }
    }

    @SpirePatch(clz = InputHelper.class, method = "updateFirst", paramtypez = {})
    public static class TouchCoordinates {
        @SpireInstrumentPatch
        public static ExprEditor instrument() {
            return new ExprEditor() {
                @Override
                public void edit(FieldAccess field) throws CannotCompileException {
                    if (!field.isReader() || !Settings.class.getName().equals(field.getClassName())) return;
                    if ("VERT_LETTERBOX_AMT".equals(field.getFieldName()) || "HORIZ_LETTERBOX_AMT".equals(field.getFieldName())) {
                        field.replace("{ $_ = sts1portrait.PortraitViewport.active() ? 0 : $proceed(); }");
                    }
                }
            };
        }
    }

    public static void moveCursor(float x, float y) {
        Gdx.input.setCursorPosition(PortraitDesktopViewport.windowX(Math.round(x)),
                PortraitDesktopViewport.windowY(Settings.HEIGHT - Math.round(y)));
    }

    @SpirePatch(clz = CInputHelper.class, method = "setCursor", paramtypez = {Hitbox.class})
    public static class ControllerCursor {
        @SpirePrefixPatch
        public static SpireReturn<Void> before(Hitbox __0) {
            if (!PortraitViewport.active() || __0 == null) return SpireReturn.Continue();
            PortraitCombatHud.revealControllerRelic(__0);
            moveCursor(CombatTouchTargets.screenX(__0), CombatTouchTargets.screenY(__0));
            return SpireReturn.Return();
        }
    }

    public static void aimCursor(int x, int y) {
        if (PortraitBattle.active()) {
            for (AbstractMonster monster : AbstractDungeon.getCurrRoom().monsters.monsters) {
                if (Math.abs(monster.hb.cX - x) < 1.1f
                        && Math.abs(Settings.HEIGHT - monster.hb.cY - y) < 1.1f) {
                    moveCursor(CombatTouchTargets.screenX(monster.hb), CombatTouchTargets.screenY(monster.hb));
                    return;
                }
            }
        }
        moveCursor(x, Settings.HEIGHT - y);
    }

    @SpirePatch(clz = AbstractPlayer.class, method = "updateControllerInput", paramtypez = {})
    public static class ControllerRawCursor {
        @SpireInstrumentPatch
        public static ExprEditor instrument() {
            return new ExprEditor() {
                @Override
                public void edit(MethodCall call) throws CannotCompileException {
                    if ("com.badlogic.gdx.Input".equals(call.getClassName()) && "setCursorPosition".equals(call.getMethodName())) {
                        call.replace("{ if (sts1portrait.PortraitViewport.active())"
                                + " sts1portrait.PortraitInput.moveCursor((float)$1, (float)(com.megacrit.cardcrawl.core.Settings.HEIGHT - $2));"
                                + " else $proceed($$); }");
                    }
                }
            };
        }
    }

    @SpirePatch(clz = AbstractPlayer.class, method = "updateTargetArrowWithKeyboard", paramtypez = {boolean.class})
    @SpirePatch(cls = "com.megacrit.cardcrawl.ui.panels.PotionPopUp", method = "updateControllerTargetInput", paramtypez = {})
    public static class ControllerAim {
        @SpireInstrumentPatch
        public static ExprEditor instrument() {
            return new ExprEditor() {
                @Override
                public void edit(MethodCall call) throws CannotCompileException {
                    if ("com.badlogic.gdx.Input".equals(call.getClassName()) && "setCursorPosition".equals(call.getMethodName())) {
                        call.replace("{ if (sts1portrait.PortraitViewport.active()) sts1portrait.PortraitInput.aimCursor($1, $2); else $proceed($$); }");
                    }
                }
            };
        }
    }

    @SpirePatch(clz = AbstractPlayer.class, method = "hoverCardInHand", paramtypez = {AbstractCard.class})
    public static class ControllerHand {
        @SpireInstrumentPatch
        public static ExprEditor instrument() {
            return new ExprEditor() {
                @Override
                public void edit(MethodCall call) throws CannotCompileException {
                    if ("com.badlogic.gdx.Input".equals(call.getClassName()) && "setCursorPosition".equals(call.getMethodName())) {
                        call.replace("{ if (sts1portrait.PortraitBattle.playingHand(this.hand) && this.toHover != null)"
                                + " sts1portrait.PortraitInput.moveCursor(this.toHover.target_x, this.toHover.target_y); else $proceed($$); }");
                    }
                }
            };
        }
    }

    @SpirePatch(clz = AbstractPlayer.class, method = "updateSingleTargetInput", paramtypez = {})
    public static class TargetTouch {
        @SpireInstrumentPatch
        public static ExprEditor instrument() {
            return new ExprEditor() {
                @Override
                public void edit(FieldAccess field) throws CannotCompileException {
                    if (field.isReader() && Settings.class.getName().equals(field.getClassName())
                            && "isTouchScreen".equals(field.getFieldName())) {
                        field.replace("{ $_ = $proceed() && !sts1portrait.PortraitViewport.active(); }");
                    }
                }
            };
        }
    }
}

package sts1portrait;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePrefixPatch;
import com.evacipated.cardcrawl.modthespire.lib.SpireReturn;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.helpers.FontHelper;
import com.megacrit.cardcrawl.helpers.Hitbox;
import com.megacrit.cardcrawl.helpers.ImageMaster;
import com.megacrit.cardcrawl.helpers.input.InputHelper;
import com.megacrit.cardcrawl.rooms.AbstractRoom;
import com.megacrit.cardcrawl.ui.panels.TopPanel;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;

public final class PortraitAutoSpire {
    private static final String TARGET_CLASS = "spirebot.CombatWinRate";
    private static final long READ_INTERVAL_NS = 250_000_000L;
    private static final int BATTLE_TRIALS = 2000;
    private static final float BAR_HEIGHT_RATIO = 0.068f;

    private static final Color STRIP_BG = new Color(0.062f, 0.086f, 0.112f, 0.98f);
    private static final Color DIVIDER_COLOR = new Color(0.20f, 0.26f, 0.30f, 0.88f);
    private static final Color LABEL_MUTED = new Color(0.67f, 0.74f, 0.80f, 0.96f);
    private static final Color HP_GREEN = new Color(0.46f, 0.92f, 0.58f, 1f);
    private static final Color WIN_GOLD = new Color(0.98f, 0.85f, 0.44f, 1f);
    private static final Color DOT_ON = new Color(0.32f, 0.92f, 0.50f, 1f);
    private static final Color DOT_SLOW = new Color(0.96f, 0.78f, 0.34f, 1f);
    private static final Color DOT_OFF = new Color(0.86f, 0.36f, 0.34f, 0.92f);

    private static final Color ON_BG = new Color(0.115f, 0.355f, 0.225f, 0.98f);
    private static final Color ON_BG_HOVER = new Color(0.155f, 0.440f, 0.280f, 0.98f);
    private static final Color ON_BORDER = new Color(0.48f, 0.86f, 0.58f, 0.94f);
    private static final Color ON_TEXT = new Color(0.94f, 1f, 0.95f, 1f);

    private static final Color OFF_BG = new Color(0.405f, 0.130f, 0.130f, 0.98f);
    private static final Color OFF_BG_HOVER = new Color(0.500f, 0.170f, 0.165f, 0.98f);
    private static final Color OFF_BORDER = new Color(0.88f, 0.48f, 0.42f, 0.92f);
    private static final Color OFF_TEXT = new Color(1f, 0.92f, 0.90f, 1f);

    private static final Color SPEED_FAST_BG = new Color(0.120f, 0.210f, 0.265f, 0.98f);
    private static final Color SPEED_FAST_HOVER = new Color(0.165f, 0.280f, 0.350f, 0.98f);
    private static final Color SPEED_FAST_BORDER = new Color(0.46f, 0.68f, 0.78f, 0.84f);

    private static final Color SPEED_SLOW_BG = new Color(0.285f, 0.205f, 0.095f, 0.98f);
    private static final Color SPEED_SLOW_HOVER = new Color(0.365f, 0.265f, 0.125f, 0.98f);
    private static final Color SPEED_SLOW_BORDER = new Color(0.90f, 0.72f, 0.36f, 0.90f);

    private static final Color SPEED_MUTED_BG = new Color(0.095f, 0.130f, 0.165f, 0.95f);
    private static final Color SPEED_MUTED_HOVER = new Color(0.135f, 0.180f, 0.225f, 0.96f);
    private static final Color SPEED_MUTED_BORDER = new Color(0.34f, 0.43f, 0.50f, 0.72f);

    private static final GlyphLayout glyphs = new GlyphLayout();
    private static final Hitbox speedHb = new Hitbox(1f, 1f);
    private static final Hitbox toggleHb = new Hitbox(1f, 1f);

    private static boolean resolved;
    private static boolean installed;
    private static Field enabledField;
    private static Field slowField;
    private static Field battleField;
    private static Field labelField;
    private static Field expectedHpField;
    private static Field nextReadField;
    private static Field nextControlReadField;
    private static Field buttonHbField;
    private static Field pressStartedField;
    private static Method readControlMethod;
    private static Method controlFileMethod;
    private static Method writeSettingMethod;
    private static Method activateMethod;

    private static String battle = "";
    private static String winRateLabel = "--/2000";
    private static String expectedHpLabel = "--";
    private static boolean cachedEnabled = true;
    private static boolean cachedSlow = false;
    private static long nextStatsRead;
    private static long nextLocalControlRead;

    private PortraitAutoSpire() {}

    static boolean available() {
        ensureResolved();
        return installed;
    }

    static boolean barActive() {
        return available()
                && PortraitCombatHud.topBarActive()
                && !Settings.hideTopBar
                && AbstractDungeon.player != null
                && AbstractDungeon.getCurrMapNode() != null
                && AbstractDungeon.getCurrRoom() != null
                && AbstractDungeon.getCurrRoom().phase == AbstractRoom.RoomPhase.COMBAT;
    }

    static float barHeight() {
        return PortraitViewport.referenceWidth() * BAR_HEIGHT_RATIO;
    }

    private static void ensureResolved() {
        if (resolved) return;
        resolved = true;
        try {
            Class<?> target = Class.forName(TARGET_CLASS);
            enabledField = optionalField(target, "enabled");
            slowField = optionalField(target, "slow");
            battleField = optionalField(target, "battle");
            labelField = optionalField(target, "label");
            expectedHpField = optionalField(target, "expectedHp");
            nextReadField = optionalField(target, "nextRead");
            nextControlReadField = optionalField(target, "nextControlRead");
            buttonHbField = optionalField(target, "buttonHb");
            pressStartedField = optionalField(target, "pressStarted");
            readControlMethod = optionalMethod(target, "readControl", long.class);
            controlFileMethod = optionalMethod(target, "controlFile");
            writeSettingMethod = optionalMethod(target, "writeSetting", Path.class, String.class);
            activateMethod = optionalMethod(target, "activate", int.class);
            installed = true;
            syncFromNativeFields();
            System.out.println("[STS1 Portrait] Auto Spire compatibility active.");
        } catch (ClassNotFoundException absent) {
            installed = false;
        } catch (Throwable error) {
            installed = false;
            System.err.println("[STS1 Portrait] Auto Spire hook resolution skipped: " + error);
        }
    }

    private static Field optionalField(Class<?> type, String name) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | SecurityException unavailable) {
            return null;
        }
    }

    private static Method optionalMethod(Class<?> type, String name, Class<?>... params) {
        try {
            Method method = type.getDeclaredMethod(name, params);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException | SecurityException unavailable) {
            return null;
        }
    }

    private static void syncFromNativeFields() {
        try {
            if (enabledField != null) cachedEnabled = enabledField.getBoolean(null);
            if (slowField != null) cachedSlow = slowField.getBoolean(null);
        } catch (IllegalAccessException ignored) {
            // Keep cached values.
        }
    }

    static void clearNativeHitbox() {
        ensureResolved();
        if (!installed) return;
        try {
            if (buttonHbField != null) {
                Hitbox hb = (Hitbox) buttonHbField.get(null);
                if (hb != null) hb.unhover();
            }
            if (pressStartedField != null) {
                pressStartedField.setInt(null, 0);
            }
        } catch (IllegalAccessException ignored) {
            // Ignore reflection access failure.
        }
    }

    static void update(float stripTop, float stripBottom) {
        if (!barActive()) {
            speedHb.unhover();
            toggleHb.unhover();
            return;
        }
        long now = System.nanoTime();
        refreshControl(now);
        refreshStats(now);
        layoutButtons(stripTop, stripBottom);

        if (CardCrawlGame.isPopupOpen) {
            speedHb.unhover();
            toggleHb.unhover();
            return;
        }

        boolean overSpeed = contains(speedHb, InputHelper.mX, InputHelper.mY);
        boolean overToggle = contains(toggleHb, InputHelper.mX, InputHelper.mY);
        speedHb.hovered = overSpeed;
        toggleHb.hovered = overToggle;

        if (InputHelper.justClickedLeft) {
            if (overToggle) {
                InputHelper.justClickedLeft = false;
                InputHelper.justReleasedClickLeft = false;
                playClickSound();
                applyControl(!cachedEnabled, cachedSlow);
            } else if (overSpeed) {
                InputHelper.justClickedLeft = false;
                InputHelper.justReleasedClickLeft = false;
                playClickSound();
                applyControl(cachedEnabled, !cachedSlow);
            }
        }
    }

    private static void playClickSound() {
        if (CardCrawlGame.sound != null) {
            CardCrawlGame.sound.play("UI_CLICK_1");
        }
    }

    private static boolean contains(Hitbox hb, float x, float y) {
        return x >= hb.x && x <= hb.x + hb.width && y >= hb.y && y <= hb.y + hb.height;
    }

    private static void layoutButtons(float stripTop, float stripBottom) {
        float w = Settings.WIDTH;
        float stripH = Math.max(1f, stripTop - stripBottom);
        float cy = (stripTop + stripBottom) * 0.5f;
        float marginX = w * 0.032f;
        float gap = w * 0.016f;
        float toggleW = w * 0.242f;
        float speedW = w * 0.150f;
        float toggleRight = w - marginX;
        float toggleLeft = toggleRight - toggleW;
        float speedRight = toggleLeft - gap;
        float speedLeft = speedRight - speedW;

        // Give the touch hitboxes full strip height for effortless thumb taps.
        toggleHb.resize(toggleW, stripH);
        toggleHb.move(toggleLeft + toggleW * 0.5f, cy);
        speedHb.resize(speedW, stripH);
        speedHb.move(speedLeft + speedW * 0.5f, cy);
    }

    private static void refreshControl(long now) {
        if (readControlMethod != null) {
            try {
                readControlMethod.invoke(null, now);
                syncFromNativeFields();
                return;
            } catch (Throwable ignored) {
                // Fall back to direct file read below.
            }
        }
        if (now < nextLocalControlRead) return;
        nextLocalControlRead = now + READ_INTERVAL_NS;
        Path control = resolveControlFile();
        try {
            String raw = new String(Files.readAllBytes(control), StandardCharsets.US_ASCII)
                    .trim().toUpperCase(Locale.ROOT);
            cachedEnabled = "RUNNING".equals(raw);
        } catch (IOException ignored) {
            // Preserve previous state when file does not yet exist.
        }
        try {
            String raw = new String(Files.readAllBytes(control.resolveSibling("bot-speed.txt")),
                    StandardCharsets.US_ASCII).trim();
            cachedSlow = "SLOW".equals(raw);
        } catch (IOException ignored) {
            cachedSlow = false;
        }
    }

    private static void applyControl(boolean nextEnabled, boolean nextSlow) {
        try {
            Path control = resolveControlFile();
            Path speed = control.resolveSibling("bot-speed.txt");
            writeSettingCompat(speed, nextSlow ? "SLOW" : "FAST");
            writeSettingCompat(control, nextEnabled ? "RUNNING" : "PAUSED");
            cachedEnabled = nextEnabled;
            cachedSlow = nextSlow;
            long nextReadAt = System.nanoTime() + READ_INTERVAL_NS;
            nextLocalControlRead = nextReadAt;
            if (enabledField != null) enabledField.setBoolean(null, nextEnabled);
            if (slowField != null) slowField.setBoolean(null, nextSlow);
            if (nextControlReadField != null) nextControlReadField.setLong(null, nextReadAt);
            return;
        } catch (Throwable fallbackNeeded) {
            if (activateMethod != null) {
                try {
                    activateMethod.invoke(null, 1);
                    syncFromNativeFields();
                    return;
                } catch (Throwable ignored) {
                    // Log below.
                }
            }
            System.err.println("[STS1 Portrait] Auto Spire switch failed: " + fallbackNeeded);
        }
    }

    private static Path resolveControlFile() {
        if (controlFileMethod != null) {
            try {
                Object result = controlFileMethod.invoke(null);
                if (result instanceof Path) return (Path) result;
            } catch (Throwable ignored) {
                // Fall through to property lookup.
            }
        }
        String defaultPath = Paths.get("spirebot", "bot-control.txt").toString();
        return Paths.get(System.getProperty("spirebot.controlFile", defaultPath));
    }

    private static void writeSettingCompat(Path target, String value) throws IOException {
        if (writeSettingMethod != null) {
            try {
                writeSettingMethod.invoke(null, target, value);
                return;
            } catch (Throwable ignored) {
                // Fall back to direct atomic write.
            }
        }
        Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp");
        Path parent = target.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.write(tmp, value.getBytes(StandardCharsets.US_ASCII));
        try {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException nonAtomic) {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void refreshStats(long now) {
        String currentBattle = Settings.seed + ":" + AbstractDungeon.actNum + ":" + AbstractDungeon.floorNum;
        if (!currentBattle.equals(battle)) {
            battle = currentBattle;
            winRateLabel = "--/" + BATTLE_TRIALS;
            expectedHpLabel = "--";
            nextStatsRead = 0L;
            mirrorStatsToNative();
        }
        if (now < nextStatsRead) return;
        nextStatsRead = now + READ_INTERVAL_NS;
        expectedHpLabel = "--";

        String defaultWinRate = Paths.get("spirebot", "combat-win-rate.txt").toString();
        Path winRateFile = Paths.get(System.getProperty("spirebot.winRateFile", defaultWinRate));
        try {
            List<String> lines = Files.readAllLines(
                    winRateFile.resolveSibling("combat-expected-hp.txt"), StandardCharsets.US_ASCII);
            if (lines.size() == 4
                    && currentBattle.equals(lines.get(0) + ":" + lines.get(1) + ":" + lines.get(2))) {
                int hp = Integer.parseInt(lines.get(3).trim());
                if (hp > 0) {
                    expectedHpLabel = Integer.toString(hp);
                }
            }
        } catch (IOException | NumberFormatException ignored) {
            // Keep "--" until native agent writes this battle's estimate.
        }

        try {
            List<String> lines = Files.readAllLines(winRateFile, StandardCharsets.US_ASCII);
            if (lines.size() == 5
                    && currentBattle.equals(lines.get(0) + ":" + lines.get(1) + ":" + lines.get(2))) {
                int wins = Integer.parseInt(lines.get(3).trim());
                int trials = Integer.parseInt(lines.get(4).trim());
                if (trials > 0 && trials <= 8000 && wins >= 0 && wins <= trials) {
                    winRateLabel = wins + "/" + BATTLE_TRIALS;
                }
            }
        } catch (IOException | NumberFormatException ignored) {
            // Keep previous winRateLabel until native agent writes this battle's stats.
        }
        mirrorStatsToNative();
    }

    private static void mirrorStatsToNative() {
        try {
            if (battleField != null) battleField.set(null, battle);
            if (labelField != null) labelField.set(null, winRateLabel);
            if (expectedHpField != null) expectedHpField.set(null, expectedHpLabel);
            if (nextReadField != null) nextReadField.setLong(null, nextStatsRead);
        } catch (IllegalAccessException ignored) {
            // Ignore reflection access failure.
        }
    }

    static void render(SpriteBatch batch, float stripTop, float stripBottom) {
        if (!barActive()) return;
        layoutButtons(stripTop, stripBottom);

        float w = Settings.WIDTH;
        float stripH = Math.max(1f, stripTop - stripBottom);
        float cy = (stripTop + stripBottom) * 0.5f;
        float marginX = w * 0.032f;
        float packed = batch.getPackedColor();

        try {
            // Subtle darker band inside the top bar to separate combat bot controls from relics.
            batch.setColor(STRIP_BG);
            batch.draw(ImageMaster.WHITE_SQUARE_IMG, 0f, stripBottom, w, stripH);
            batch.setColor(DIVIDER_COLOR);
            batch.draw(ImageMaster.WHITE_SQUARE_IMG, 0f, stripTop - 1.5f, w, 1.5f);

            // Status indicator dot on the left.
            float dotSize = Math.max(10f, stripH * 0.17f);
            float cursorX = marginX;
            batch.setColor(cachedEnabled ? (cachedSlow ? DOT_SLOW : DOT_ON) : DOT_OFF);
            PortraitUi.drawCutCorner(batch,
                    cursorX, cy - dotSize * 0.5f, cursorX + dotSize, cy + dotSize * 0.5f, dotSize * 0.34f);
            cursorX += dotSize + w * 0.016f;

            boolean zh = isChinese();
            float readoutRight = speedHb.x - w * 0.018f;
            float readoutWidth = Math.max(40f, readoutRight - cursorX);
            float labelCap = Math.min(stripH * 0.255f, w * 0.0185f);
            float valueCap = Math.min(stripH * 0.305f, w * 0.0218f);

            // Readout 1: Predicted HP.
            String hpTitle = zh ? "预计HP" : "HP";
            float hpColWidth = readoutWidth * 0.41f;
            float hpTitleW = drawLeftText(batch, PortraitFonts.body(), hpTitle,
                    cursorX, cy, hpColWidth * 0.62f, labelCap, LABEL_MUTED);
            float hpValX = cursorX + hpTitleW + w * 0.010f;
            drawLeftText(batch, PortraitFonts.header(), expectedHpLabel,
                    hpValX, cy, Math.max(20f, cursorX + hpColWidth - hpValX), valueCap, HP_GREEN);

            // Readout 2: Winning routes.
            float winStartX = cursorX + hpColWidth + w * 0.012f;
            float winColWidth = Math.max(30f, readoutRight - winStartX);
            String winTitle = zh ? "胜率" : "Win";
            float winTitleW = drawLeftText(batch, PortraitFonts.body(), winTitle,
                    winStartX, cy, winColWidth * 0.38f, labelCap, LABEL_MUTED);
            float winValX = winStartX + winTitleW + w * 0.010f;
            drawLeftText(batch, PortraitFonts.header(), winRateLabel,
                    winValX, cy, Math.max(20f, readoutRight - winValX), valueCap, WIN_GOLD);

            // Visual button geometry (slightly inset vertically inside the full-height hitbox).
            float btnH = stripH * 0.72f;
            float btnBottom = cy - btnH * 0.5f;
            float btnTop = cy + btnH * 0.5f;
            float cut = Math.min(btnH * 0.22f, w * 0.012f);
            float border = Math.max(2f, btnH * 0.042f);
            float btnCap = Math.min(btnH * 0.38f, w * 0.0205f);

            // Button 1: Speed (Fast / Slow).
            boolean speedHover = speedHb.hovered && !CardCrawlGame.isPopupOpen;
            Color speedBorder = !cachedEnabled
                    ? SPEED_MUTED_BORDER
                    : (cachedSlow ? SPEED_SLOW_BORDER : SPEED_FAST_BORDER);
            Color speedFill = !cachedEnabled
                    ? (speedHover ? SPEED_MUTED_HOVER : SPEED_MUTED_BG)
                    : (cachedSlow
                            ? (speedHover ? SPEED_SLOW_HOVER : SPEED_SLOW_BG)
                            : (speedHover ? SPEED_FAST_HOVER : SPEED_FAST_BG));
            Color speedTextColor = !cachedEnabled
                    ? LABEL_MUTED
                    : (cachedSlow ? WIN_GOLD : Settings.CREAM_COLOR);
            String speedText = zh ? (cachedSlow ? "慢速" : "快速") : (cachedSlow ? "Slow" : "Fast");
            drawOctButton(batch, speedHb.x, btnBottom, speedHb.x + speedHb.width, btnTop,
                    cut, border, speedBorder, speedFill, speedText, btnCap, speedTextColor);

            // Button 2: Master On / Off switch.
            boolean toggleHover = toggleHb.hovered && !CardCrawlGame.isPopupOpen;
            Color toggleBorder = cachedEnabled ? ON_BORDER : OFF_BORDER;
            Color toggleFill = cachedEnabled
                    ? (toggleHover ? ON_BG_HOVER : ON_BG)
                    : (toggleHover ? OFF_BG_HOVER : OFF_BG);
            Color toggleTextColor = cachedEnabled ? ON_TEXT : OFF_TEXT;
            String toggleText = zh
                    ? (cachedEnabled ? "自动 · 开" : "自动 · 关")
                    : (cachedEnabled ? "Auto: ON" : "Auto: OFF");
            drawOctButton(batch, toggleHb.x, btnBottom, toggleHb.x + toggleHb.width, btnTop,
                    cut, border, toggleBorder, toggleFill, toggleText, btnCap, toggleTextColor);
        } finally {
            batch.setColor(packed);
        }
    }

    private static void drawOctButton(SpriteBatch batch, float left, float bottom, float right, float top,
            float cut, float border, Color borderColor, Color fillColor,
            String text, float targetCap, Color textColor) {
        batch.setColor(borderColor);
        PortraitUi.drawCutCorner(batch, left, bottom, right, top, cut);
        batch.setColor(fillColor);
        PortraitUi.drawCutCorner(batch, left + border, bottom + border, right - border, top - border,
                Math.max(1f, cut - border * 0.6f));
        drawCenteredText(batch, PortraitFonts.header(), text,
                (left + right) * 0.5f, (bottom + top) * 0.5f, (right - left) * 0.84f, targetCap, textColor);
    }

    private static float drawLeftText(SpriteBatch batch, BitmapFont font, String text,
            float x, float cy, float maxWidth, float targetCap, Color color) {
        if (text == null || text.isEmpty()) return 0f;
        float oldX = font.getData().scaleX;
        float oldY = font.getData().scaleY;
        float baseCap = Math.max(1f, font.getCapHeight());
        glyphs.setText(font, text);
        float fit = Math.min(maxWidth / Math.max(1f, glyphs.width), targetCap / baseCap);
        font.getData().setScale(oldX * fit, oldY * fit);
        try {
            glyphs.setText(font, text);
            float cap = font.getCapHeight();
            FontHelper.renderFontLeftTopAligned(batch, font, text, x, cy + cap * 0.5f, color);
            return glyphs.width;
        } finally {
            font.getData().setScale(oldX, oldY);
        }
    }

    private static void drawCenteredText(SpriteBatch batch, BitmapFont font, String text,
            float cx, float cy, float maxWidth, float targetCap, Color color) {
        if (text == null || text.isEmpty()) return;
        float oldX = font.getData().scaleX;
        float oldY = font.getData().scaleY;
        float baseCap = Math.max(1f, font.getCapHeight());
        glyphs.setText(font, text);
        float fit = Math.min(maxWidth / Math.max(1f, glyphs.width), targetCap / baseCap);
        font.getData().setScale(oldX * fit, oldY * fit);
        try {
            FontHelper.renderFontCentered(batch, font, text, cx, cy, color);
        } finally {
            font.getData().setScale(oldX, oldY);
        }
    }

    private static boolean isChinese() {
        return Settings.language == Settings.GameLanguage.ZHS
                || Settings.language == Settings.GameLanguage.ZHT;
    }

    @SpirePatch(cls = TARGET_CLASS, method = "Postfix",
            paramtypez = {TopPanel.class, SpriteBatch.class}, optional = true)
    public static class SuppressLandscapeRender {
        @SpirePrefixPatch
        public static SpireReturn<Void> before(TopPanel panel, SpriteBatch sb) {
            return PortraitCombatHud.topBarActive() ? SpireReturn.Return() : SpireReturn.Continue();
        }
    }

    @SpirePatch(cls = TARGET_CLASS + "$Update", method = "Postfix",
            paramtypez = {TopPanel.class}, optional = true)
    public static class SuppressLandscapeUpdate {
        @SpirePrefixPatch
        public static SpireReturn<Void> before(TopPanel panel) {
            if (!PortraitCombatHud.topBarActive()) return SpireReturn.Continue();
            clearNativeHitbox();
            return SpireReturn.Return();
        }
    }
}

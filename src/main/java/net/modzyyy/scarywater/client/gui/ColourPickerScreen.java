package net.modzyyy.scarywater.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.modzyyy.scarywater.ClientConfig;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Consumer;

public class ColourPickerScreen extends Screen {
    private static final int SQUARE = 120;
    private static final int HUE_WIDTH = 14;
    private static final int GAP = 8;
    private static final int PRESET = 14;
    private static final int[] PRESETS = {
            0xFF5555, 0xFF9F1C, 0xFFE14D, 0x55FF55, 0x2EC4B6, 0x03C0FF, 0x3A6FF7, 0xA25CFF,
            0xFF5FA2, 0xFF9CC8, 0xFFFFFF, 0xAAAAAA, 0x5AD2F0, 0x0E3A2C, 0x1B4F72, 0x000000
    };

    @Nullable
    private final Screen parent;
    private final Consumer<String> onDone;
    private final int original;

    private float hue;
    private float saturation;
    private float value;

    private EditBox hexBox;
    private boolean updatingHexBox = false;
    private Drag drag = Drag.NONE;

    private enum Drag { NONE, SQUARE, HUE }

    public ColourPickerScreen(@Nullable Screen parent, Component title, int rgb, Consumer<String> onDone) {
        super(Component.translatable("scarywater.colourPicker.title", title));
        this.parent = parent;
        this.onDone = onDone;
        this.original = rgb & 0xFFFFFF;
        setFromRgb(original);
    }

    private int left() {
        return width / 2 - (SQUARE + GAP + HUE_WIDTH + GAP + 100) / 2;
    }

    private int top() {
        return height / 2 - (SQUARE + GAP + PRESET * 2 + 2) / 2;
    }

    private int hueLeft() {
        return left() + SQUARE + GAP;
    }

    private int sideLeft() {
        return hueLeft() + HUE_WIDTH + GAP;
    }

    private int presetsTop() {
        return top() + SQUARE + GAP;
    }

    @Override
    protected void init() {
        int side = sideLeft();

        hexBox = new EditBox(font, side, top() + 44, 100, 20, Component.translatable("scarywater.colourPicker.hex"));
        hexBox.setMaxLength(7);
        hexBox.setResponder(text -> {
            if (updatingHexBox) {
                return;
            }

            int rgb = ClientConfig.parseHexColor(text, -1);

            if (rgb >= 0) {
                setFromRgb(rgb);
                hexBox.setTextColor(0xE0E0E0);
            } else {
                hexBox.setTextColor(0xFF5555);
            }
        });
        addRenderableWidget(hexBox);
        refreshHexBox();

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> {
            onDone.accept(hex(currentRgb()));
            onClose();
        }).bounds(side, top() + 72, 100, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
                .bounds(side, top() + 96, 100, 20).build());
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, top() - 20, 0xFFFFFF);

        int x = left();
        int y = top();

        graphics.fill(x - 1, y - 1, x + SQUARE + 1, y + SQUARE + 1, 0xFF000000);

        for (int column = 0; column < SQUARE; column++) {
            float s = column / (float) (SQUARE - 1);
            int topColour = 0xFF000000 | Mth.hsvToRgb(hue, s, 1.0F);
            graphics.fillGradient(x + column, y, x + column + 1, y + SQUARE, topColour, 0xFF000000);
        }

        int markerX = x + Math.round(saturation * (SQUARE - 1));
        int markerY = y + Math.round((1.0F - value) * (SQUARE - 1));
        int ring = value > 0.6F ? 0xFF000000 : 0xFFFFFFFF;
        graphics.renderOutline(markerX - 3, markerY - 3, 7, 7, ring);

        int hx = hueLeft();
        graphics.fill(hx - 1, y - 1, hx + HUE_WIDTH + 1, y + SQUARE + 1, 0xFF000000);

        for (int row = 0; row < SQUARE; row++) {
            float h = row / (float) SQUARE;
            graphics.fill(hx, y + row, hx + HUE_WIDTH, y + row + 1, 0xFF000000 | Mth.hsvToRgb(h, 1.0F, 1.0F));
        }

        int hueY = y + Math.round(hue * (SQUARE - 1));
        graphics.fill(hx - 2, hueY - 1, hx + HUE_WIDTH + 2, hueY + 2, 0xFFFFFFFF);
        graphics.fill(hx - 1, hueY, hx + HUE_WIDTH + 1, hueY + 1, 0xFF000000);

        for (int i = 0; i < PRESETS.length; i++) {
            int px = x + (i % 8) * (PRESET + 2);
            int py = presetsTop() + (i / 8) * (PRESET + 2);
            graphics.fill(px - 1, py - 1, px + PRESET + 1, py + PRESET + 1, 0xFF000000);
            graphics.fill(px, py, px + PRESET, py + PRESET, 0xFF000000 | PRESETS[i]);
        }

        int side = sideLeft();
        graphics.drawString(font, Component.translatable("scarywater.colourPicker.preview"), side, y, 0xA0A0A0);
        graphics.fill(side - 1, y + 11, side + 101, y + 37, 0xFF000000);
        graphics.fill(side, y + 12, side + 50, y + 36, 0xFF000000 | original);
        graphics.fill(side + 50, y + 12, side + 100, y + 36, 0xFF000000 | currentRgb());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (inside(mouseX, mouseY, left(), top(), SQUARE, SQUARE)) {
                drag = Drag.SQUARE;
                pick(mouseX, mouseY);
                return true;
            }

            if (inside(mouseX, mouseY, hueLeft(), top(), HUE_WIDTH, SQUARE)) {
                drag = Drag.HUE;
                pick(mouseX, mouseY);
                return true;
            }

            for (int i = 0; i < PRESETS.length; i++) {
                int px = left() + (i % 8) * (PRESET + 2);
                int py = presetsTop() + (i / 8) * (PRESET + 2);

                if (inside(mouseX, mouseY, px, py, PRESET, PRESET)) {
                    setFromRgb(PRESETS[i]);
                    refreshHexBox();
                    return true;
                }
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (drag != Drag.NONE) {
            pick(mouseX, mouseY);
            return true;
        }

        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        drag = Drag.NONE;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void pick(double mouseX, double mouseY) {
        float fx = (float) Mth.clamp((mouseX - left()) / (SQUARE - 1), 0.0, 1.0);
        float fy = (float) Mth.clamp((mouseY - top()) / (SQUARE - 1), 0.0, 1.0);

        if (drag == Drag.SQUARE) {
            saturation = fx;
            value = 1.0F - fy;
        } else if (drag == Drag.HUE) {
            hue = Math.min(fy, 0.999F);
        }

        refreshHexBox();
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private int currentRgb() {
        return Mth.hsvToRgb(hue, saturation, value) & 0xFFFFFF;
    }

    private void refreshHexBox() {
        if (hexBox == null) {
            return;
        }

        updatingHexBox = true;
        hexBox.setValue(hex(currentRgb()));
        hexBox.setTextColor(0xE0E0E0);
        updatingHexBox = false;
    }

    private static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    private void setFromRgb(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;

        value = max;
        saturation = max <= 0.0F ? 0.0F : delta / max;

        if (delta > 0.0F) {
            float h;

            if (max == r) {
                h = (g - b) / delta;
            } else if (max == g) {
                h = 2.0F + (b - r) / delta;
            } else {
                h = 4.0F + (r - g) / delta;
            }

            h /= 6.0F;
            hue = h < 0.0F ? h + 1.0F : h;
        }
    }
}

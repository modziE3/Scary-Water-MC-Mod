package net.modzyyy.scarywater.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.modzyyy.scarywater.ClientConfig;
import net.minecraft.client.gui.components.AbstractContainerWidget;

import java.util.List;

public class ColourField extends AbstractContainerWidget {
    private static final int SWATCH_SIZE = 20;
    private static final int GAP = 2;

    private final EditBox box;
    private final Button swatch;

    public ColourField(EditBox box, Component name) {
        super(box.getX(), box.getY(), box.getWidth(), box.getHeight(), name);
        this.box = box;
        this.box.setWidth(box.getWidth() - SWATCH_SIZE - GAP);
        this.swatch = Button.builder(Component.empty(), button -> openPicker())
                .bounds(0, 0, SWATCH_SIZE, SWATCH_SIZE)
                .tooltip(Tooltip.create(Component.translatable("scarywater.colourPicker.open")))
                .build();
        layoutChildren();
    }

    private void openPicker() {
        Minecraft minecraft = Minecraft.getInstance();
        int current = ClientConfig.parseHexColor(box.getValue(), 0xFFFFFF);
        minecraft.setScreen(new ColourPickerScreen(minecraft.screen, getMessage(), current, box::setValue));
    }

    private void layoutChildren() {
        box.setX(getX());
        box.setY(getY());
        swatch.setX(getX() + getWidth() - SWATCH_SIZE);
        swatch.setY(getY());
    }

    @Override
    public void setX(int x) {
        super.setX(x);
        layoutChildren();
    }

    @Override
    public void setY(int y) {
        super.setY(y);
        layoutChildren();
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return List.of(box, swatch);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        layoutChildren();
        box.render(graphics, mouseX, mouseY, partialTick);
        swatch.render(graphics, mouseX, mouseY, partialTick);

        int colour = ClientConfig.parseHexColor(box.getValue(), -1);
        int x = swatch.getX() + 4;
        int y = swatch.getY() + 4;
        int size = SWATCH_SIZE - 8;
        graphics.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF000000);

        if (colour >= 0) {
            graphics.fill(x, y, x + size, y + size, 0xFF000000 | colour);
        } else {
            graphics.fill(x, y, x + size, y + size, 0xFF555555);
            graphics.drawCenteredString(Minecraft.getInstance().font, "x", x + size / 2, y + 2, 0xFFFF5555);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        box.updateNarration(output);
    }
}

package com.qqchoke99.spzr.client;

import com.qqchoke99.spzr.config.SPZRConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** In-game Forge config screen for SPZR's audio toggles and intensity controls. */
public final class SPZRConfigScreen extends Screen {
    private final Screen parent;
    private int occlusionStrength;
    private int reverbStrength;
    private int echoStrength;
    private boolean occlusionEnabled;
    private boolean reverbEnabled;
    private boolean echoEnabled;
    private boolean rtAudioBetaEnabled;

    public SPZRConfigScreen(Screen parent) {
        super(Component.literal("Sound Physics Zero Remastered"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        occlusionStrength = SPZRConfig.OCCLUSION_STRENGTH.get();
        reverbStrength = SPZRConfig.REVERB_STRENGTH.get();
        echoStrength = SPZRConfig.ECHO_STRENGTH.get();
        occlusionEnabled = SPZRConfig.OCCLUSION.get();
        reverbEnabled = SPZRConfig.REVERB.get();
        echoEnabled = SPZRConfig.ECHO.get();
        rtAudioBetaEnabled = SPZRConfig.RT_AUDIO_BETA.get();

        int sliderWidth = Math.min(300, this.width - 40);
        int sliderX = (this.width - sliderWidth) / 2;
        int controlWidth = Math.min(145, (this.width - 48) / 2);
        int leftX = this.width / 2 - controlWidth - 4;
        int rightX = this.width / 2 + 4;
        // Fit all controls into the usable height on small Android GUI scales as well
        // as desktop, leaving a dedicated row for each slider and toggle.
        int sliderStartY = Math.min(Math.max(72, this.height / 2 - 84), this.height - 185);
        int controlsY = sliderStartY + 80;

        this.addRenderableWidget(new PercentSlider(sliderX, sliderStartY, sliderWidth, 20,
                "Occlusion strength", occlusionStrength, 200, value -> occlusionStrength = value));
        this.addRenderableWidget(new PercentSlider(sliderX, sliderStartY + 28, sliderWidth, 20,
                "Reverb strength", reverbStrength, 100, value -> reverbStrength = value));
        this.addRenderableWidget(new PercentSlider(sliderX, sliderStartY + 56, sliderWidth, 20,
                "Echo strength", echoStrength, 100, value -> echoStrength = value));

        this.addRenderableWidget(Button.builder(toggleText("Occlusion", occlusionEnabled), button -> {
            occlusionEnabled = !occlusionEnabled;
            button.setMessage(toggleText("Occlusion", occlusionEnabled));
        }).bounds(leftX, controlsY, controlWidth, 20).build());
        this.addRenderableWidget(Button.builder(toggleText("Reverb", reverbEnabled), button -> {
            reverbEnabled = !reverbEnabled;
            button.setMessage(toggleText("Reverb", reverbEnabled));
        }).bounds(rightX, controlsY, controlWidth, 20).build());
        this.addRenderableWidget(Button.builder(toggleText("Echo", echoEnabled), button -> {
            echoEnabled = !echoEnabled;
            button.setMessage(toggleText("Echo", echoEnabled));
        }).bounds(leftX, controlsY + 25, controlWidth, 20).build());
        this.addRenderableWidget(Button.builder(toggleText("RT Audio (Beta)", rtAudioBetaEnabled), button -> {
            rtAudioBetaEnabled = !rtAudioBetaEnabled;
            button.setMessage(toggleText("RT Audio (Beta)", rtAudioBetaEnabled));
        }).bounds(rightX, controlsY + 25, controlWidth, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Done"), button -> saveAndClose())
                .bounds(leftX, controlsY + 50, controlWidth, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> closeWithoutSaving())
                .bounds(rightX, controlsY + 50, controlWidth, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font,
                "RT Audio (Beta) measures room decay for PCM reverb.",
                this.width / 2, 48, 0xA0A0A0);
    }

    @Override
    public void onClose() {
        closeWithoutSaving();
    }

    private void saveAndClose() {
        boolean reverbNeedsReload = SPZRConfig.REVERB.get() != reverbEnabled
                || SPZRConfig.REVERB_STRENGTH.get() != reverbStrength
                || SPZRConfig.RT_AUDIO_BETA.get() != rtAudioBetaEnabled;
        SPZRConfig.OCCLUSION_STRENGTH.set(occlusionStrength);
        SPZRConfig.REVERB_STRENGTH.set(reverbStrength);
        SPZRConfig.ECHO_STRENGTH.set(echoStrength);
        SPZRConfig.OCCLUSION.set(occlusionEnabled);
        SPZRConfig.REVERB.set(reverbEnabled);
        SPZRConfig.ECHO.set(echoEnabled);
        SPZRConfig.RT_AUDIO_BETA.set(rtAudioBetaEnabled);
        SPZRConfig.SPEC.save();
        if (reverbNeedsReload && this.minecraft != null) {
            this.minecraft.getSoundManager().reload();
        }
        this.minecraft.setScreen(parent);
    }

    private void closeWithoutSaving() {
        this.minecraft.setScreen(parent);
    }

    private static Component toggleText(String name, boolean enabled) {
        return Component.literal(name + ": " + (enabled ? "On" : "Off"));
    }

    private static final class PercentSlider extends AbstractSliderButton {
        private final String label;
        private final int maximum;
        private final java.util.function.IntConsumer onChange;

        private PercentSlider(int x, int y, int width, int height, String label,
                              int initialValue, int maximum, java.util.function.IntConsumer onChange) {
            super(x, y, width, height, Component.empty(), Math.max(0, Math.min(maximum, initialValue)) / (double) maximum);
            this.label = label;
            this.maximum = maximum;
            this.onChange = onChange;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            int value = (int) Math.round(this.value * maximum);
            setMessage(Component.literal(label + ": " + value + "%"));
        }

        @Override
        protected void applyValue() {
            onChange.accept((int) Math.round(this.value * maximum));
        }
    }
}

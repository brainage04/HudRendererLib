package io.github.brainage04.hudrendererlib.recording;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.minecraftmodconventions.ClientGameTestMouse;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestTyping;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntSupplier;
import me.shedaniel.clothconfig2.api.AbstractConfigEntry;
import me.shedaniel.clothconfig2.gui.ClothConfigScreen;
import me.shedaniel.clothconfig2.gui.entries.BooleanListEntry;
import me.shedaniel.clothconfig2.gui.entries.DropdownBoxEntry;
import me.shedaniel.clothconfig2.gui.entries.IntegerSliderEntry;
import me.shedaniel.clothconfig2.gui.entries.SubCategoryListEntry;
import me.shedaniel.clothconfig2.gui.widget.SearchFieldEntry;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.phys.Vec2;

@SuppressWarnings("UnstableApiUsage") // Fabric's GameTest API is marked unstable
final class ScreenMouse {
    private static final int OPEN_TICKS = 2;
    private static final int SHORTCUT_TICKS = 3;
    private static final int SCREEN_TIMEOUT_TICKS = 60;
    private static final int MAX_WHEEL_TURNS = 40;
    private static final double WHEEL_NOTCHES = 3.0D;

    /** The height of a Cloth Config category header, which its rows start below. */
    private static final int HEADER_HEIGHT = 24;

    private static final int HEADER_CENTRE = 10;

    /** Where the buttons stand, as a share of the list's width. A header takes a click anywhere. */
    private static final float BUTTON_COLUMN = 0.86F;

    /** From the button column to the middle of a text field, whose Reset button is beside it. */
    private static final int FIELD_OFFSET = 40;

    private final ClientGameTestContext context;
    private final IntSupplier drawnFrames;

    ScreenMouse(final ClientGameTestContext context, final IntSupplier drawnFrames) {
        this.context = context;
        this.drawnFrames = drawnFrames;
    }

    void click(final Vec2 at) {
        ClientGameTestMouse.click(this.context, at, InputConstants.MOUSE_BUTTON_LEFT);
    }

    void drag(final Vec2 from, final Vec2 to) {
        ClientGameTestMouse.glideTo(this.context, from);
        ClientGameTestMouse.drag(this.context, List.of(from, to), InputConstants.MOUSE_BUTTON_LEFT);
    }

    void pointAtButton(final String label) {
        ClientGameTestMouse.glideTo(
                this.context,
                this.context.computeOnClient(client -> centre(button(client, label))));
    }

    void clickButton(final String label) {
        this.click(this.context.computeOnClient(client -> centre(button(client, label))));
    }

    void openConfig(final KeyMapping key) {
        this.context.getInput().pressKey(key);
        this.context.waitFor(
                client -> client.gui.screen() instanceof ClothConfigScreen, SCREEN_TIMEOUT_TICKS);
        this.context.waitTicks(OPEN_TICKS);
    }

    /** The recorder's keyboard covers the right end of this button. */
    void saveConfig() {
        this.click(
                this.context.computeOnClient(
                        client -> {
                            final Button save = button(client, "Save & Quit");
                            return new Vec2(save.getX() + save.getWidth() / 4.0F, centre(save).y);
                        }));
        this.context.waitFor(client -> client.gui.screen() == null, SCREEN_TIMEOUT_TICKS);
    }

    private <T extends AbstractConfigEntry<?>> T entry(
            final Class<T> type, final String setting, final String... categories) {
        SubCategoryListEntry category = null;
        for (final String name : categories) {
            final SubCategoryListEntry parent = category;
            category =
                    this.context.computeOnClient(
                            client -> find(rows(client, parent), SubCategoryListEntry.class, name));
            if (!category.isExpanded()) {
                this.clickRow(category, ScreenMouse::headerCentre);
            }
        }
        final SubCategoryListEntry parent = category;
        return this.context.computeOnClient(client -> find(rows(client, parent), type, setting));
    }

    /** Types the name of a setting into the search field, so that only its row is left. */
    void search(final String setting) {
        final SearchFieldEntry field =
                this.context.computeOnClient(
                        client ->
                                config(client).listWidget.children().stream()
                                        .map(Object.class::cast)
                                        .filter(SearchFieldEntry.class::isInstance)
                                        .map(SearchFieldEntry.class::cast)
                                        .findFirst()
                                        .orElseThrow());
        this.clickRow(
                field,
                ignored -> {
                    final ClothConfigScreen screen = config(Minecraft.getInstance());
                    return new Vec2(
                            screen.listWidget.left + screen.listWidget.width / 2.0F,
                            rowTop(screen, field) + HEADER_CENTRE);
                });
        ClientGameTestStages.hold(
                () -> {
                    ClientGameTestTyping.type(this.context, setting);
                    this.waitForFrame();
                });
    }

    /** Pastes the name of an option over the old one, because a half typed name shows an error. */
    void choose(final String setting, final String option, final String... categories) {
        final DropdownBoxEntry<?> entry = this.entry(DropdownBoxEntry.class, setting, categories);
        this.clickRow(entry, ignored -> fieldCentre(entry));
        ClientGameTestStages.allowInstantText(
                this.context, option, "Ctrl and V paste it, because half a name shows an error");
        ClientGameTestStages.hold(
                () -> {
                    this.context.runOnClient(client -> client.keyboardHandler.setClipboard(option));
                    this.context.getInput().holdControl();
                    this.pressWithControl(InputConstants.KEY_A, 'a');
                    this.pressWithControl(InputConstants.KEY_V, 'v');
                    this.context.getInput().releaseControl();
                    this.context.waitTicks(OPEN_TICKS);
                });
        if (!entry.getValue().toString().equals(option)) {
            throw new AssertionError(setting + " is " + entry.getValue() + ", not " + option);
        }
    }

    void toggle(final String setting) {
        final BooleanListEntry entry = this.entry(BooleanListEntry.class, setting);
        final Boolean before = entry.getValue();
        this.clickRow(entry, ignored -> centre(widgetIn(entry, Button.class)));
        if (before.equals(entry.getValue())) {
            throw new AssertionError("The click did not switch " + setting);
        }
    }

    /** TestInputImpl.pressOrReleaseKey passes no modifiers on, so the screen gets them here. */
    private void pressWithControl(final int key, final char letter) {
        this.context.getInput().holdKeyFor(key, SHORTCUT_TICKS);
        this.context.runOnClient(
                client ->
                        client.gui
                                .screen()
                                .keyPressed(
                                        new KeyEvent(
                                                key,
                                                letter,
                                                InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER,
                                                false)));
    }

    /** Drags the slider of a setting to a share of its width. */
    void slide(final String setting, final float share, final String... categories) {
        final IntegerSliderEntry entry = this.entry(IntegerSliderEntry.class, setting, categories);
        this.scrollTo(entry);
        final AbstractWidget slider = widgetIn(entry, AbstractSliderButton.class);
        final Vec2 from = this.context.computeOnClient(client -> centre(slider));
        this.drag(from, new Vec2(slider.getX() + (slider.getWidth() - 1) * share, from.y));
    }

    private void clickRow(
            final AbstractConfigEntry<?> entry, final Function<AbstractConfigEntry<?>, Vec2> at) {
        this.scrollTo(entry);
        this.click(this.context.computeOnClient(client -> at.apply(entry)));
    }

    private void scrollTo(final AbstractConfigEntry<?> entry) {
        for (int turn = 0; turn < MAX_WHEEL_TURNS; turn++) {
            final int direction =
                    this.context.computeOnClient(
                            client -> {
                                final ClothConfigScreen screen = config(client);
                                final int top = rowTop(screen, entry);
                                if (top < screen.listWidget.top) {
                                    return 1;
                                }
                                return top + 2 * HEADER_CENTRE > screen.listWidget.bottom ? -1 : 0;
                            });
            if (direction == 0) {
                // A button stands where it was last drawn, which an opened group above it changes.
                this.waitForFrame();
                return;
            }
            this.context.getInput().scroll(direction * WHEEL_NOTCHES);
            this.waitForScroll();
        }
        throw new AssertionError("Could not scroll to " + entry.getFieldName().getString());
    }

    /** The list glides to its new place after a turn of the wheel. */
    private void waitForScroll() {
        double before = Double.NaN;
        double now = this.context.computeOnClient(client -> config(client).listWidget.getScroll());
        while (Math.abs(now - before) > 0.5D || Double.isNaN(before)) {
            this.waitForFrame();
            before = now;
            now = this.context.computeOnClient(client -> config(client).listWidget.getScroll());
        }
    }

    /** The list glides with the frames, which a computer without a graphics card draws slowly. */
    private void waitForFrame() {
        final int drawn = this.context.computeOnClient(client -> this.drawnFrames.getAsInt());
        do {
            this.context.waitTick();
        } while (this.context.computeOnClient(client -> this.drawnFrames.getAsInt()) == drawn);
    }

    private static Vec2 headerCentre(final AbstractConfigEntry<?> entry) {
        final ClothConfigScreen screen = config(Minecraft.getInstance());
        return new Vec2(
                screen.listWidget.left + screen.listWidget.width * BUTTON_COLUMN,
                rowTop(screen, entry) + HEADER_CENTRE);
    }

    /** The text of such a setting stands where the other settings have their button. */
    private static Vec2 fieldCentre(final AbstractConfigEntry<?> entry) {
        final Vec2 row = headerCentre(entry);
        return new Vec2(row.x - FIELD_OFFSET, row.y);
    }

    private static Vec2 centre(final AbstractWidget button) {
        return new Vec2(
                button.getX() + button.getWidth() / 2.0F,
                button.getY() + button.getHeight() / 2.0F);
    }

    private static Button button(final Minecraft client, final String label) {
        return client.gui.screen().children().stream()
                .filter(Button.class::isInstance)
                .map(Button.class::cast)
                .filter(button -> button.getMessage().getString().equals(label))
                .findFirst()
                .orElseThrow(
                        () -> new AssertionError(client.gui.screen() + " has no button " + label));
    }

    private static <T extends AbstractWidget> T widgetIn(
            final ContainerEventHandler row, final Class<T> type) {
        return row.children().stream()
                .filter(type::isInstance)
                .map(type::cast)
                .findFirst()
                .orElseThrow(() -> new AssertionError(row + " has no " + type.getSimpleName()));
    }

    private static ClothConfigScreen config(final Minecraft client) {
        if (client.gui.screen() instanceof final ClothConfigScreen screen) {
            return screen;
        }
        throw new AssertionError("Expected the config editor, not " + client.gui.screen());
    }

    @SuppressWarnings({"unchecked", "rawtypes"}) // Cloth Config returns the rows as raw entries
    private static List<? extends AbstractConfigEntry<?>> rows(
            final Minecraft client, final SubCategoryListEntry parent) {
        return parent == null
                ? (List<? extends AbstractConfigEntry<?>>)
                        (List) config(client).listWidget.children()
                : (List<? extends AbstractConfigEntry<?>>) (List) parent.filteredEntries();
    }

    /** The search hides rows, and the list counts only the others. */
    @SuppressWarnings({"unchecked", "rawtypes"}) // Cloth Config returns the rows as raw entries
    private static List<? extends AbstractConfigEntry<?>> shownRows(
            final ClothConfigScreen screen) {
        return (List<? extends AbstractConfigEntry<?>>) (List) screen.listWidget.visibleChildren();
    }

    private static <T extends AbstractConfigEntry<?>> T find(
            final List<? extends AbstractConfigEntry<?>> rows,
            final Class<T> type,
            final String name) {
        for (final AbstractConfigEntry<?> row : rows) {
            if (type.isInstance(row) && row.getFieldName().getString().equals(name)) {
                return type.cast(row);
            }
        }
        throw new AssertionError("The config editor has no row " + name);
    }

    private static int rowTop(final ClothConfigScreen screen, final AbstractConfigEntry<?> wanted) {
        final List<? extends AbstractConfigEntry<?>> rows = shownRows(screen);
        for (int index = 0; index < rows.size(); index++) {
            final int top = rowTop(rows.get(index), screen.listWidget.getRowTop(index), wanted);
            if (top != Integer.MIN_VALUE) {
                return top;
            }
        }
        throw new AssertionError(wanted.getFieldName().getString() + " is not on the screen");
    }

    private static int rowTop(
            final AbstractConfigEntry<?> row, final int top, final AbstractConfigEntry<?> wanted) {
        if (row == wanted) {
            return top;
        }
        if (row instanceof final SubCategoryListEntry category && category.isExpanded()) {
            int childTop = top + HEADER_HEIGHT;
            for (final AbstractConfigEntry<?> child : rows(Minecraft.getInstance(), category)) {
                final int found = rowTop(child, childTop, wanted);
                if (found != Integer.MIN_VALUE) {
                    return found;
                }
                childTop += child.getItemHeight();
            }
        }
        return Integer.MIN_VALUE;
    }
}

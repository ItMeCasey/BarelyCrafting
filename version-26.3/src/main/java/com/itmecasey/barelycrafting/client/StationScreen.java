package com.itmecasey.barelycrafting.client;

import com.itmecasey.barelycrafting.Settings;
import com.itmecasey.barelycrafting.ViewMath;
import com.itmecasey.barelycrafting.menu.StationMenu;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.MouseKey;
import com.itmecasey.barelycore.api.client.Panels;
import com.itmecasey.barelycore.api.client.screen.CoreContainerScreen;
import com.itmecasey.barelycore.api.layout.Rect;
import com.itmecasey.barelycore.api.theme.Theme.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The Crafting Station screen: a column of tweak buttons on the left, the 3x3 grid, the result, and lines that say where
 * ingredients come from. Drawn by Barely Core, so it follows the player's theme.
 */
public class StationScreen extends CoreContainerScreen<StationMenu> {
    public static final int WIDTH = 176;
    public static final int HEIGHT = 198;
    private static final int BLUE = 0xFF2A5FD0;

    public StationScreen(StationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = StationMenu.PLAYER_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        // Keep the Connected panel on screen: when the window is narrow the whole screen moves right just enough.
        int needed = VIEW_W + PANEL_GAP + 4;
        if (panelLeft() < needed) {
            moveTo(needed, panelTop());
        }
    }

    @Override
    protected void initWidgets() {
        addExtraArea(() -> new Rect(panelX(), panelTop(), VIEW_W, panelHeightConnected()));
        List<Spec> specs = new ArrayList<>();
        specs.add(new Spec("clear", "clear", StationMenu.BTN_CLEAR, "buttons.clear", () -> !menu.gridEmpty()));
        specs.add(new Spec("rotate", "rotate", StationMenu.BTN_ROTATE, "buttons.rotate", () -> !menu.gridEmpty()));
        specs.add(new Spec("mirror", "mirror", StationMenu.BTN_MIRROR, "buttons.mirror", () -> !menu.gridEmpty()));
        specs.add(new Spec("balance", "balance", StationMenu.BTN_BALANCE, "buttons.balance", () -> !menu.gridEmpty()));
        specs.add(new Spec("refill", "refill", StationMenu.BTN_REFILL, "buttons.refill", () -> !menu.gridEmpty()));
        specs.add(new Spec("craft_all", "craft_all", StationMenu.BTN_CRAFT_ALL, "buttons.craft_all", menu::resultReady));
        int row = 0;
        for (Spec s : specs) {
            if (!Settings.getBool(s.setting)) {
                continue;
            }
            int id = s.id;
            addRenderableWidget(new IconButton(leftPos + 20 + (row % 2) * 16, topPos + StationMenu.GRID_Y + 2 + (row / 2) * 18, s.icon,
                    Component.translatable("gui.barelycrafting.tip_" + s.key), s.usable, () -> press(id)));
            row++;
        }
    }

    /** Where the main panel really sits (the tour aims the mouse with it). */
    public int guiLeft() {
        return leftPos;
    }

    public int guiTop() {
        return topPos;
    }

    private record Spec(String key, String icon, int id, String setting, java.util.function.BooleanSupplier usable) {
    }

    private void press(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    // ---- Drawing ----

    @Override
    protected void drawBackground(Canvas canvas, int mouseX, int mouseY, float partialTick) {
        drawConnected(canvas, mouseX, mouseY);
        super.drawBackground(canvas, mouseX, mouseY, partialTick);
        for (Slot s : menu.slots) {
            if (s.index == StationMenu.RESULT) {
                canvas.fill(leftPos + s.x - 5, topPos + s.y - 5, leftPos + s.x + 21, topPos + s.y + 21, canvas.color(Color.SLOT));
            }
        }
        // The arrow from the grid to the result.
        int ax = leftPos + 113;
        int ay = topPos + 55;
        int color = canvas.color(Color.TEXT_MUTED);
        canvas.fill(ax, ay + 2, ax + 14, ay + 8, color);
        for (int i = 0; i < 6; i++) {
            canvas.fill(ax + 14 + i, ay + i, ax + 15 + i, ay + 10 - i, color);
        }
    }

    private static final String[] SIDES = {"down", "up", "north", "south", "west", "east"};
    private static final int VIEW_W = 190;
    private static final int VIEW_H = StationMenu.VIEW_Y + StationMenu.VIEW_ROWS * 18 + 8;
    private static final int BAR_X = 174;
    private static final int BAR_H = StationMenu.VIEW_ROWS * 18;
    /** Room between the Connected panel and the main panel, for Barely Core's theme button. */
    public static final int PANEL_GAP = 16;
    private boolean draggingBar;
    private int sentRow = -1;

    private int panelX() {
        return leftPos - VIEW_W - PANEL_GAP;
    }

    private int maxRow() {
        return ViewMath.maxRow(menu.neighborTotal(menu.selectedTab()), StationMenu.VIEW_COLS, StationMenu.VIEW_ROWS);
    }

    private int panelHeightConnected() {
        return menu.storages() == 0 ? 36 : VIEW_H;
    }

    /** The panel left of the screen: a tab per connected storage (its block), and the selected storage's slots, scrollable. */
    private void drawConnected(Canvas canvas, int mouseX, int mouseY) {
        int n = menu.storages();
        int x = panelX();
        int y = topPos;
        Panels.panel(canvas, x, y, VIEW_W, panelHeightConnected());
        if (n == 0) {
            canvas.text(Component.translatable("gui.barelycrafting.connected"), x + 8, y + 7, canvas.color(Color.TEXT));
            return;
        }
        int sel = menu.selectedTab();
        int hovered = tabAt(mouseX, mouseY);
        for (int i = 0; i < n; i++) {
            int tx = x + 6 + i * 24;
            int ty = y + 5;
            Panels.button(canvas, tx, ty, 22, 24, i == hovered, i == sel);
            canvas.item(new net.minecraft.world.item.ItemStack(menu.neighborBlock(i).asItem()), tx + 3, ty + 4);
        }
        int max = maxRow();
        if (max > 0) {
            int bx = x + BAR_X;
            int by = y + StationMenu.VIEW_Y;
            canvas.fill(bx, by, bx + 6, by + BAR_H, canvas.color(Color.TRACK));
            int handle = Math.max(10, BAR_H * StationMenu.VIEW_ROWS / (max + StationMenu.VIEW_ROWS));
            int hy = by + (BAR_H - handle) * menu.viewScroll() / max;
            canvas.fill(bx, hy, bx + 6, hy + handle, canvas.color(draggingBar ? Color.ACCENT : Color.TEXT_MUTED));
        }
    }

    /** The tab under the mouse, or -1. */
    private int tabAt(double mx, double my) {
        for (int i = 0; i < menu.storages(); i++) {
            int tx = panelX() + 6 + i * 24;
            if (mx >= tx && mx < tx + 22 && my >= topPos + 5 && my < topPos + 29) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mx, int my) {
        int tab = tabAt(mx, my);
        if (tab >= 0) {
            int side = menu.neighborSide(tab);
            String where = side >= 0 && side < 6 ? Component.translatable("gui.barelycrafting.side_" + SIDES[side]).getString() : "";
            java.util.List<Component> lines = new java.util.ArrayList<>();
            lines.add(menu.neighborBlock(tab).getName());
            lines.add(Component.literal(where + "  " + menu.neighborUsed(tab) + "/" + menu.neighborTotal(tab)));
            g.setComponentTooltipForNextFrame(font, lines, mx, my);
            return;
        }
        super.extractTooltip(g, mx, my);
    }

    private void scrollTo(int row) {
        row = Math.max(0, Math.min(row, maxRow()));
        if (sentRow == menu.viewScroll()) {
            sentRow = -1;
        }
        if (row != menu.viewScroll() && row != sentRow) {
            sentRow = row;
            press(StationMenu.BTN_SCROLL + menu.selectedTab() * 10000 + row);
        }
    }

    private void scrollFromMouse(double mouseY) {
        int max = maxRow();
        int handle = Math.max(10, BAR_H * StationMenu.VIEW_ROWS / (max + StationMenu.VIEW_ROWS));
        double frac = (mouseY - (topPos + StationMenu.VIEW_Y) - handle / 2.0) / Math.max(1, BAR_H - handle);
        scrollTo((int) Math.round(frac * max));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (menu.storages() > 0 && x >= panelX() && x < panelX() + VIEW_W && y >= topPos && y < topPos + VIEW_H) {
            int base = sentRow >= 0 && sentRow != menu.viewScroll() ? sentRow : menu.viewScroll();
            if (scrollY != 0) {
                scrollTo(base + (scrollY > 0 ? -1 : 1));
            }
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    protected boolean onClick(double x, double y, MouseKey key) {
        int tab = tabAt(x, y);
        if (tab >= 0) {
            press(StationMenu.BTN_TAB + tab);
            return true;
        }
        int bx = panelX() + BAR_X;
        if (maxRow() > 0 && x >= bx && x < bx + 6 && y >= topPos + StationMenu.VIEW_Y && y < topPos + StationMenu.VIEW_Y + BAR_H) {
            draggingBar = true;
            scrollFromMouse(y);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingBar) {
            scrollFromMouse(event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingBar = false;
        return super.mouseReleased(event);
    }

    @Override
    protected void drawLabels(Canvas canvas, int mouseX, int mouseY) {
        super.drawLabels(canvas, mouseX, mouseY);
        canvas.text(playerInventoryTitle, inventoryLabelX, inventoryLabelY, canvas.color(Color.TEXT));
    }

    @Override
    protected void extractSlot(GuiGraphicsExtractor g, Slot slot, int mx, int my) {
        super.extractSlot(g, slot, mx, my);
        if (slot.index < StationMenu.GRID && slot.hasItem() && menu.stockAt(slot.index) > 0) {
            // A small blue chest mark in the corner: the neighbors hold more of this item.
            g.nextStratum();
            int x = slot.x;
            int y = slot.y;
            g.fill(x, y, x + 5, y + 5, 0xFF000000);
            g.fill(x + 1, y + 1, x + 4, y + 4, BLUE);
            g.fill(x + 1, y + 2, x + 4, y + 3, 0xFFFFFFFF);
        }
    }
}

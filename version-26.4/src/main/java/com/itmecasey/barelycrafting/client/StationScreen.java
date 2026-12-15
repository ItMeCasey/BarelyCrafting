package com.itmecasey.barelycrafting.client;

import com.itmecasey.barelycrafting.Settings;
import com.itmecasey.barelycrafting.ViewMath;
import com.itmecasey.barelycrafting.menu.StationMenu;
import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.client.MouseKey;
import com.itmecasey.barelycore.api.client.Panels;
import com.itmecasey.barelycore.api.client.screen.CoreContainerScreen;
import com.itmecasey.barelycore.api.layout.Rect;
import com.itmecasey.barelycore.api.gui.Glyph;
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
        specs.add(new Spec("clear", glyph("clear"), StationMenu.BTN_CLEAR, "buttons.clear", () -> !menu.gridEmpty()));
        specs.add(new Spec("rotate", glyph("rotate"), StationMenu.BTN_ROTATE, "buttons.rotate", () -> !menu.gridEmpty()));
        specs.add(new Spec("mirror", glyph("mirror"), StationMenu.BTN_MIRROR, "buttons.mirror", () -> !menu.gridEmpty()));
        specs.add(new Spec("balance", glyph("balance"), StationMenu.BTN_BALANCE, "buttons.balance", () -> !menu.gridEmpty()));
        specs.add(new Spec("refill", glyph("refill"), StationMenu.BTN_REFILL, "buttons.refill", () -> !menu.gridEmpty()));
        List<Spec> visible = specs.stream().filter(s -> Settings.getBool(s.setting)).toList();
        for (int i = 0; i < visible.size(); i++) {
            Spec s = visible.get(i);
            int row = i / 3;
            int rowCount = Math.min(3, visible.size() - row * 3);
            int col = i % 3;
            int x = leftPos + 4 + (3 - rowCount) * 8 + col * 16;
            int y = topPos + StationMenu.GRID_Y + 2 + row * 16;
            addRenderableWidget(new IconButton(x, y, s.icon, Component.translatable("gui.barelycrafting.tip_" + s.key),
                    s.usable, shift -> press(s.id)));
        }
        Spec inventoryCraft = new Spec("craft_all", glyph("craft_all"), StationMenu.BTN_CRAFT_ALL,
                "buttons.craft_all", menu::resultReady);
        Spec storageCraft = new Spec("craft_storage", Glyph.ITEMS, StationMenu.BTN_CRAFT_STORAGE_ONCE, "buttons.craft_all",
                () -> menu.storages() > 0 && !menu.neighborLocked(menu.selectedTab()) && menu.resultReady());
        if (Settings.getBool(inventoryCraft.setting)) {
            addRenderableWidget(new IconButton(leftPos + 135, topPos + 73, inventoryCraft.icon,
                    Component.translatable("gui.barelycrafting.tip_" + inventoryCraft.key), inventoryCraft.usable,
                    shift -> press(shift ? StationMenu.BTN_CRAFT_STORAGE : inventoryCraft.id)));
            addRenderableWidget(new IconButton(leftPos + 149, topPos + 73, storageCraft.icon,
                    Component.translatable("gui.barelycrafting.tip_" + storageCraft.key), storageCraft.usable,
                    shift -> press(shift ? StationMenu.BTN_CRAFT_STORAGE : storageCraft.id)));
        }
    }

    /** Where the main panel really sits (the tour aims the mouse with it). */
    public int guiLeft() {
        return leftPos;
    }

    public int guiTop() {
        return topPos;
    }

    private static Glyph glyph(String name) {
        return new Glyph("barelycrafting", name);
    }

    private record Spec(String key, Glyph icon, int id, String setting, java.util.function.BooleanSupplier usable) {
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
    private static final int BAR_X = 174;
    private static final int LOCK_X = 169;
    /** Room between the Connected panel and the main panel, for Barely Core's theme button. */
    public static final int PANEL_GAP = 4;
    private boolean draggingBar;
    private MouseKey storageDrag;
    private int dragSide;
    private int dragScroll;
    private int dragStart;
    private final java.util.Set<Integer> dragSlots = new java.util.LinkedHashSet<>();
    private int sentRow = -1;

    private int panelX() {
        return leftPos - VIEW_W - PANEL_GAP;
    }

    private int maxRow() {
        return ViewMath.maxRow(menu.neighborTotal(menu.selectedTab()), StationMenu.VIEW_COLS, StationMenu.VIEW_ROWS);
    }

    private int panelHeightConnected() {
        if (menu.storages() == 0) return 0;
        int total = menu.neighborTotal(menu.selectedTab());
        return total == 0 ? 36 : StationMenu.VIEW_Y + visibleRows() * 18 + 8;
    }

    private int visibleRows() {
        if (menu.storages() == 0) return 0;
        int total = menu.neighborTotal(menu.selectedTab());
        return total == 0 ? 0 : Math.min(StationMenu.VIEW_ROWS,
                Math.max(1, (total + StationMenu.VIEW_COLS - 1) / StationMenu.VIEW_COLS));
    }

    private int barHeight() {
        return visibleRows() * 18;
    }

    /** The panel left of the screen: a tab per connected storage (its block), and the selected storage's slots, scrollable. */
    private void drawConnected(Canvas canvas, int mouseX, int mouseY) {
        int n = menu.storages();
        if (n == 0) return;
        int x = panelX();
        int y = topPos;
        Panels.panel(canvas, x, y, VIEW_W, panelHeightConnected());
        int sel = menu.selectedTab();
        int hovered = tabAt(mouseX, mouseY);
        for (int i = 0; i < n; i++) {
            int tx = x + 6 + i * 24;
            int ty = y + 5;
            Panels.button(canvas, tx, ty, 22, 24, i == hovered, i == sel);
            canvas.item(new net.minecraft.world.item.ItemStack(menu.neighborBlock(i).asItem()), tx + 3, ty + 4);
            if (menu.neighborLocked(i)) {
                int border = 0xFFF04444;
                canvas.fill(tx, ty, tx + 22, ty + 2, border);
                canvas.fill(tx, ty + 22, tx + 22, ty + 24, border);
                canvas.fill(tx, ty + 2, tx + 2, ty + 22, border);
                canvas.fill(tx + 20, ty + 2, tx + 22, ty + 22, border);
            }
        }
        boolean locked = menu.neighborLocked(sel);
        Rect lock = lockArea();
        Panels.button(canvas, lock.x(), lock.y(), 16, 16, lock.contains(mouseX, mouseY), locked);
        canvas.glyphIn(locked ? Glyph.LOCK : Glyph.UNLOCK, lock.x(), lock.y(), 16, 16,
                canvas.color(locked ? Color.ACCENT : Color.TEXT));
        int max = maxRow();
        if (max > 0) {
            int barHeight = barHeight();
            int rows = visibleRows();
            int bx = x + BAR_X;
            int by = y + StationMenu.VIEW_Y;
            canvas.fill(bx, by, bx + 6, by + barHeight, canvas.color(Color.TRACK));
            int handle = Math.max(10, barHeight * rows / (max + rows));
            int hy = by + (barHeight - handle) * menu.viewScroll() / max;
            canvas.fill(bx, hy, bx + 6, hy + handle, canvas.color(draggingBar ? Color.ACCENT : Color.TEXT_MUTED));
        }
    }

    private Rect lockArea() {
        return new Rect(panelX() + LOCK_X, topPos + 9, 16, 16);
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

    /** The lock and storage tab tooltips; slot tooltips belong to the slot widgets on this version. */
    private void extraTooltip(GuiGraphicsExtractor g, int mx, int my) {
        if (menu.storages() > 0 && lockArea().contains(mx, my)) {
            String key = menu.neighborLocked(menu.selectedTab()) ? "unlock_storage" : "lock_storage";
            g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("gui.barelycrafting." + key)), mx, my);
            return;
        }
        int tab = tabAt(mx, my);
        if (tab >= 0) {
            int side = menu.neighborSide(tab);
            String where = side >= 0 && side < 6 ? Component.translatable("gui.barelycrafting.side_" + SIDES[side]).getString() : "";
            java.util.List<Component> lines = new java.util.ArrayList<>();
            lines.add(menu.neighborBlock(tab).getName());
            if (menu.neighborLocked(tab)) lines.add(Component.translatable("gui.barelycrafting.storage_locked"));
            lines.add(Component.literal(where + "  " + menu.neighborUsed(tab) + "/" + menu.neighborTotal(tab)));
            g.setComponentTooltipForNextFrame(font, lines, mx, my);
            return;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        extraTooltip(g, g.mouseX(), g.mouseY());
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
        int barHeight = barHeight();
        int rows = visibleRows();
        int handle = Math.max(10, barHeight * rows / (max + rows));
        double frac = (mouseY - (topPos + StationMenu.VIEW_Y) - handle / 2.0) / Math.max(1, barHeight - handle);
        scrollTo((int) Math.round(frac * max));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (menu.storages() > 0 && x >= panelX() && x < panelX() + VIEW_W && y >= topPos && y < topPos + panelHeightConnected()) {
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
        if (menu.storages() > 0 && lockArea().contains(x, y)) {
            int side = menu.neighborSide(menu.selectedTab());
            if (key == MouseKey.LEFT && side >= 0) press(StationMenu.BTN_STORAGE_LOCK + side);
            return true;
        }
        int tab = tabAt(x, y);
        if (tab >= 0) {
            press(StationMenu.BTN_TAB + tab);
            return true;
        }
        int slot = storageSlotAt(x, y);
        if (slot >= 0 && (key == MouseKey.LEFT || key == MouseKey.RIGHT)) {
            int side = menu.neighborSide(menu.selectedTab());
            if (menu.getCarried().isEmpty()) {
                clickStorage(side, slot, key);
            } else {
                storageDrag = key;
                dragSide = side;
                dragScroll = menu.viewScroll();
                dragStart = slot;
                dragSlots.clear();
                addDragSlot(slot);
            }
            return true;
        }
        int bx = panelX() + BAR_X;
        if (maxRow() > 0 && x >= bx && x < bx + 6 && y >= topPos + StationMenu.VIEW_Y && y < topPos + StationMenu.VIEW_Y + barHeight()) {
            draggingBar = true;
            scrollFromMouse(y);
            return true;
        }
        return false;
    }

    private int storageSlotAt(double x, double y) {
        if (menu.storages() == 0) return -1;
        int dx = (int) Math.floor(x - leftPos - StationMenu.VIEW_X);
        int dy = (int) Math.floor(y - topPos - StationMenu.VIEW_Y);
        if (dx < 0 || dx >= StationMenu.VIEW_COLS * 18 || dy < 0 || dy >= visibleRows() * 18
                || dx % 18 >= 16 || dy % 18 >= 16) return -1;
        int slot = (menu.viewScroll() + dy / 18) * StationMenu.VIEW_COLS + dx / 18;
        return slot < menu.neighborTotal(menu.selectedTab()) ? slot : -1;
    }

    private void clickStorage(int side, int slot, MouseKey key) {
        press(StationMenu.BTN_STORAGE_SLOT + side * StationMenu.STORAGE_SIDE_STRIDE
                + slot * 2 + (key == MouseKey.RIGHT ? 1 : 0));
    }

    private boolean stillDraggingStorage() {
        return menu.storages() > 0 && dragSide == menu.neighborSide(menu.selectedTab())
                && dragScroll == menu.viewScroll() && !menu.getCarried().isEmpty();
    }

    private void addDragSlot(int slot) {
        if (slot < 0 || !stillDraggingStorage() || dragSlots.size() >= menu.getCarried().getCount()) return;
        var carried = menu.getCarried();
        var stack = menu.getSlot(StationMenu.PLAYER_END + slot - dragScroll * StationMenu.VIEW_COLS).getItem();
        if (stack.isEmpty() || (net.minecraft.world.item.ItemStack.isSameItemSameComponents(stack, carried)
                && stack.getCount() < stack.getMaxStackSize())) dragSlots.add(slot);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (storageDrag != null) {
            addDragSlot(storageSlotAt(event.x(), event.y()));
            return true;
        }
        if (draggingBar) {
            scrollFromMouse(event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (storageDrag != null) {
            if (stillDraggingStorage()) {
                if (dragSlots.size() <= 1) {
                    if (storageSlotAt(event.x(), event.y()) == dragStart) clickStorage(dragSide, dragStart, storageDrag);
                } else {
                    int amount = storageDrag == MouseKey.RIGHT ? 1 : menu.getCarried().getCount() / dragSlots.size();
                    for (int slot : dragSlots) {
                        press(StationMenu.BTN_STORAGE_DRAG + dragSide * StationMenu.DRAG_SIDE_STRIDE
                                + slot * StationMenu.DRAG_SLOT_STRIDE + Math.min(amount, StationMenu.DRAG_SLOT_STRIDE - 1));
                    }
                }
            }
            storageDrag = null;
            dragSlots.clear();
            return true;
        }
        draggingBar = false;
        return super.mouseReleased(event);
    }

    @Override
    protected void drawLabels(Canvas canvas, int mouseX, int mouseY) {
        super.drawLabels(canvas, mouseX, mouseY);
        canvas.text(playerInventoryTitle, inventoryLabelX, inventoryLabelY, canvas.color(Color.TEXT));
    }

    /** Slots draw themselves as widgets on this version; the marks go over them afterwards. */
    @Override
    protected void extractSlots(GuiGraphicsExtractor g) {
        super.extractSlots(g);
        g.pose().pushMatrix();
        g.pose().translate(leftPos, topPos);
        for (Slot slot : menu.slots) {
            if (slot.isActive()) slotMarks(g, slot);
        }
        g.pose().popMatrix();
    }

    private void slotMarks(GuiGraphicsExtractor g, Slot slot) {
        if (storageDrag != null && slot.index >= StationMenu.PLAYER_END
                && dragSlots.contains(dragScroll * StationMenu.VIEW_COLS + slot.index - StationMenu.PLAYER_END)) {
            g.nextStratum();
            g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x5080B8FF);
        }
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

package com.locatorheads;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.waypoints.PartialTickSupplier;
import net.minecraft.world.waypoints.TrackedWaypoint;
import org.slf4j.LoggerFactory;

/** Draws the heads of the other players on the locator bar, with the distance under them. */
public final class HeadsBar {
    /** From here on the server only tells the direction of a player. */
    private static final int FAR = 332;
    private static final double SEEN = 60;
    private static final Identifier UP = Identifier.withDefaultNamespace("hud/locator_bar_arrow_up"), DOWN = Identifier.withDefaultNamespace("hud/locator_bar_arrow_down");
    private static final int[][] AROUND = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
    private static final Map<UUID, Integer> KNOWN = new HashMap<>();
    private static long knownAt;
    private static boolean broken;

    /** @param side -1 or 1 when the player is behind you, on the left or on the right */
    private record Head(PlayerInfo player, int x, float distance, boolean more, int color, int height, int side) {}

    private HeadsBar() {}

    static void learn(Distances message) {
        KNOWN.clear();
        for (Distances.Entry entry : message.players()) KNOWN.put(entry.player(), entry.blocks());
        knownAt = System.currentTimeMillis();
    }

    /** @return false when it didn't work, then Minecraft draws its own dots */
    public static boolean draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (broken) return false;
        try {
            paint(g, delta);
            return true;
        } catch (RuntimeException | LinkageError e) {
            broken = true;
            LoggerFactory.getLogger("locatorheads").error("The heads can't be drawn, you see the normal dots", e);
            return false;
        }
    }

    private static void paint(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Entity me = mc.getCameraEntity();
        if (me == null || mc.player == null) return;
        Config config = LocatorHeadsClient.config;
        Level level = me.level();
        TickRateManager ticks = level.tickRateManager();
        PartialTickSupplier part = entity -> delta.getGameTimeDeltaPartialTick(!ticks.isEntityFrozen(entity));
        int left = Mth.ceil((g.guiWidth() - 9) / 2.0F), top = g.guiHeight() - 29;
        boolean fresh = System.currentTimeMillis() - knownAt < 3500;
        List<Head> heads = new ArrayList<>();
        mc.player.connection.getWaypointManager().forEachWaypoint(me, way -> {
            UUID id = way.id().left().orElse(null);
            if (me.getUUID().equals(id)) return;
            double angle = way.yawAngleToCamera(level, mc.gameRenderer.mainCamera(), part);
            int side = angle <= -SEEN ? -1 : angle > SEEN ? 1 : 0;
            PlayerInfo player = id == null ? null : mc.player.connection.getPlayerInfo(id);
            if (side != 0 && (player == null || !config.behind)) return;
            int x = left + Mth.floor(Mth.clamp(angle, -SEEN, SEEN) * 173 / 2 / SEEN);
            TrackedWaypoint.PitchDirection pitch = side != 0 ? TrackedWaypoint.PitchDirection.NONE : way.pitchDirectionToCamera(level, mc.gameRenderer, part);
            int height = pitch == TrackedWaypoint.PitchDirection.UP ? 1 : pitch == TrackedWaypoint.PitchDirection.DOWN ? -1 : 0;
            int color = way.icon().color.orElseGet(() -> ARGB.setBrightness(ARGB.color(255, way.id().map(UUID::hashCode, String::hashCode)), 0.9F));
            double distance = Math.sqrt(way.distanceSquared(me));
            if (player == null) {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, mc.gui.hud.getWaypointStyles().get(way.icon().style).sprite((float) distance), x, top - 2, 9, 9, color);
                if (height != 0) g.blitSprite(RenderPipelines.GUI_TEXTURED, height > 0 ? UP : DOWN, x + 1, height > 0 ? top - 6 : top + 6, 7, 5);
                return;
            }
            Entity seen = level.getPlayerByUUID(id);
            boolean more = false;
            if (seen != null) distance = me.distanceTo(seen);
            else if (fresh && KNOWN.containsKey(id)) distance = KNOWN.get(id);
            else if (!(distance < 1.0E7)) {
                distance = FAR;
                more = true;
            }
            heads.add(new Head(player, x, (float) distance, more, color, height, side));
        });
        if (heads.isEmpty()) return;
        heads.sort(Comparator.comparingDouble(Head::distance));
        int size = config.heads == Config.Size.BIG ? 12 : 8, y = top + 6 - size;
        for (int i = heads.size() - 1; i >= 0; i--) { // the nearest player is on top
            Head head = heads.get(i);
            int x = head.x() + 4 - size / 2;
            g.fill(x - 1, y - 1, x + size + 1, y + size + 1, head.color());
            PlayerFaceExtractor.extractRenderState(g, head.player().getSkin(), x, y, size);
            if (head.side() != 0) g.fill(x, y, x + size, y + size, 0x90000000);
            if (head.height() != 0 && !config.distance) g.blitSprite(RenderPipelines.GUI_TEXTURED, head.height() > 0 ? UP : DOWN, head.x() + 1, head.height() > 0 ? y - 5 : top + 7, 7, 5);
        }
        float gui = (float) mc.getWindow().getGuiScale();
        boolean names = config.names == Config.Names.ALWAYS || config.names == Config.Names.TAB && mc.options.keyPlayerList.isDown();
        if (config.distance) text(g, mc.font, heads, top + 7.5F, gui, config.numbers == Config.Size.BIG, HeadsBar::distance);
        if (names) text(g, mc.font, heads, y - 6, gui, config.numbers == Config.Size.BIG, head -> head.player().getProfile().name());
    }

    private interface Words { String of(Head head); }

    /**
     * Small text. Its pixels fit exactly on the pixels of your monitor. When two heads are close to each other, the text of the player that is
     * further away moves a bit to the side. If that isn't enough, only the nearest player has a text.
     */
    private static void text(GuiGraphicsExtractor g, Font font, List<Head> heads, float y, float gui, boolean big, Words words) {
        float pixel = 1 / gui, scale = Math.max(1, Math.round(gui * 0.5F) + (big ? 1 : 0)) * pixel;
        if (big && y < g.guiHeight() - 24) y -= 8 * pixel;
        List<float[]> used = new ArrayList<>();
        for (Head head : heads) {
            String text = words.of(head);
            float half = font.width(text) * scale / 2, center = place(used, head.x() + 4.5F, half);
            if (Float.isNaN(center)) continue;
            used.add(new float[] {center, half});
            g.pose().pushMatrix();
            g.pose().translate(Math.round((center - half + scale / 2) * gui) / gui, Math.round(y * gui) / gui);
            g.pose().scale(scale, scale);
            for (int[] o : AROUND) g.text(font, text, o[0], o[1], 0xFF101010, false);
            g.text(font, text, 0, 0, head.side() == 0 ? 0xFFFFFFFF : 0xFFB0B0B0, false);
            g.pose().popMatrix();
        }
    }

    /** The nearest free place for a text, or NaN when there is none next to the head. */
    private static float place(List<float[]> used, float center, float half) {
        float best = Float.NaN;
        for (int i = -1; i < used.size() * 2; i++) {
            float[] other = i < 0 ? null : used.get(i / 2);
            float spot = other == null ? center : other[0] + (other[1] + half + 1.5F) * (i % 2 == 0 ? 1 : -1);
            if (Math.abs(spot - center) > 9 || !Float.isNaN(best) && Math.abs(best - center) <= Math.abs(spot - center)) continue;
            if (used.stream().noneMatch(o -> Math.abs(o[0] - spot) < o[1] + half + 1)) best = spot;
        }
        return best;
    }

    private static String distance(Head head) {
        String blocks = head.distance() < 1000 ? Math.round(head.distance()) + "m" : String.format(Locale.ROOT, "%.1fkm", head.distance() / 1000);
        String text = blocks + (head.more() ? "+" : "") + (head.height() > 0 ? " \u25B2" : head.height() < 0 ? " \u25BC" : "");
        return head.side() < 0 ? "< " + text : head.side() > 0 ? text + " >" : text;
    }
}

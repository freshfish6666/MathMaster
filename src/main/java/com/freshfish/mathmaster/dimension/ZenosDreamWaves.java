package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.init.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

/** Bounded, generated-once rosters; individual kinds are persisted, not recomputed on entry. */
public final class ZenosDreamWaves {
    public static final int WAVES = 5, MAX_MEMBERS = 21;
    private ZenosDreamWaves() {}
    public enum Kind {
        ZOMBIE, NINE, SKELETON, SKELETON_DEMON, EIGHT, SEVEN, SIX, GEOMETRY_HOLDER;
        public EntityType<? extends Mob> type() {
            return switch (this) {
                case ZOMBIE -> EntityType.ZOMBIE; case NINE -> ModEntities.NINE.get();
                case SKELETON -> EntityType.SKELETON; case SKELETON_DEMON -> ModEntities.SKELETON_DEMON.get();
                case EIGHT -> ModEntities.EIGHT.get(); case SEVEN -> ModEntities.SEVEN.get();
                case SIX -> ModEntities.SIX.get(); case GEOMETRY_HOLDER -> ModEntities.GEOMETRY_HOLDER.get();
            };
        }
        public String id() { return name().toLowerCase(Locale.ROOT); }
        static Kind read(String id, int legacyWave) {
            for (var kind : values()) if (kind.id().equals(id)) return kind;
            return switch (legacyWave) { case 2 -> SKELETON; case 3 -> SKELETON_DEMON; default -> ZOMBIE; };
        }
    }
    public static List<Kind> roster(int wave, int players) {
        if (players <= 0) return List.of();
        var list = new ArrayList<Kind>();
        switch (wave) {
            case 1 -> { add(list, Kind.ZOMBIE, scaled(6,3,players)); add(list, Kind.NINE, scaled(5,2,players)); }
            case 2 -> { add(list, Kind.SKELETON, scaled(5,2,players)); add(list, Kind.SKELETON_DEMON, scaled(4,2,players)); }
            case 3 -> { add(list, Kind.ZOMBIE, scaled(8,4,players)); add(list, Kind.NINE, scaled(7,3,players));
                add(list, Kind.EIGHT, scaled(5,2,players)); add(list, Kind.SEVEN, 1); }
            case 4 -> { add(list, Kind.SEVEN, scaled(3,2,players)); add(list, Kind.SIX, 1); }
            case 5 -> add(list, Kind.GEOMETRY_HOLDER, scaled(2,1,players));
            default -> throw new IllegalArgumentException("Invalid dream wave " + wave);
        }
        return List.copyOf(list);
    }
    private static int scaled(int cap, int each, int n) { return (int)Math.min(cap, (long)each*n); }
    private static void add(List<Kind> list, Kind kind, int count) { for (int i=0;i<count;i++) list.add(kind); }
}

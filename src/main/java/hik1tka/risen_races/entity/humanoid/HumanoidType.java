package hik1tka.risen_races.entity.humanoid;

import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.Registries;
import net.minecraft.village.VillagerType;
import net.minecraft.world.biome.Biome;

public enum HumanoidType {
    PLAINS((byte) 0),
    DESERT((byte) 1),
    JUNGLE((byte) 2),
    SAVANNA((byte) 3),
    SNOW((byte) 4),
    SWAMP((byte) 5),
    TAIGA((byte) 6);

    private final byte id;

    HumanoidType(byte id) {
        this.id = id;
    }

    public byte getId() {
        return id;
    }

    /** Груба температурна група типу. Болото і рівнини вважаються помірними. */
    public enum Temperature {
        HOT, COLD, TEMPERATE
    }

    public Temperature getTemperature() {
        return switch (this) {
            case DESERT, SAVANNA, JUNGLE -> Temperature.HOT;
            case SNOW, TAIGA -> Temperature.COLD;
            case PLAINS, SWAMP -> Temperature.TEMPERATE;
        };
    }

    /**
     * Чи має істота цього типу змінити тип, опинившись у біомі типу {@code local}.
     * Змінюється лише коли місцевий біом жаркий або холодний, а тип істоти іншої
     * температури: холод <-> спека, а також помірний (рівнини, болото) -> жаркий/холодний.
     * Рівнини й болото як місцевий біом нікого не змінюють, тож рівнини <-> болото не міняється.
     */
    public boolean shouldAdaptTo(HumanoidType local) {
        Temperature localTemperature = local.getTemperature();
        if (localTemperature == Temperature.TEMPERATE) return false;
        return this.getTemperature() != localTemperature;
    }

    /** Тип, який істота матиме в біомі типу {@code local}: місцевий, якщо треба адаптуватись, інакше свій. */
    public HumanoidType adaptedTo(HumanoidType local) {
        return shouldAdaptTo(local) ? local : this;
    }

    public static HumanoidType fromId(byte id) {
        return switch (id) {
            case 1 -> DESERT;
            case 2 -> JUNGLE;
            case 3 -> SAVANNA;
            case 4 -> SNOW;
            case 5 -> SWAMP;
            case 6 -> TAIGA;
            default -> PLAINS;
        };
    }

    public static HumanoidType fromBiome(RegistryEntry<Biome> biome) {
        VillagerType vanillaType = VillagerType.forBiome(biome);

        String vanillaId = Registries.VILLAGER_TYPE
                .getId(vanillaType)
                .getPath();

        return switch (vanillaId) {
            case "desert" -> DESERT;
            case "jungle" -> JUNGLE;
            case "savanna" -> SAVANNA;
            case "snow" -> SNOW;
            case "swamp" -> SWAMP;
            case "taiga" -> TAIGA;
            default -> PLAINS;
        };
    }
}

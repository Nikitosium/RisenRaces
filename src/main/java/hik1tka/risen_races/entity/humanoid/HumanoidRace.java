package hik1tka.risen_races.entity.humanoid;

import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;

public enum HumanoidRace {

    HUMAN(
            new Identifier("risen_races", "textures/entity/humanoid/human.png"),
            SoundEvents.ENTITY_VILLAGER_AMBIENT,
            SoundEvents.ENTITY_VILLAGER_HURT,
            SoundEvents.ENTITY_VILLAGER_DEATH,
            DangerBehavior.FLEE
    ),
    RIZEN_PIGLIN(
            new Identifier("risen_races", "textures/entity/humanoid/rizen_piglin.png"),
            SoundEvents.ENTITY_PIGLIN_AMBIENT,
            SoundEvents.ENTITY_PIGLIN_HURT,
            SoundEvents.ENTITY_PIGLIN_DEATH,
            DangerBehavior.FIGHT
    ),
    RYNAR(
            new Identifier("risen_races", "textures/entity/humanoid/rynar.png"),
            SoundEvents.ENTITY_VILLAGER_AMBIENT,
            SoundEvents.ENTITY_VILLAGER_HURT,
            SoundEvents.ENTITY_VILLAGER_DEATH,
            DangerBehavior.FLEE
    );

    private final Identifier texture;
    private final SoundEvent ambientSound;
    private final SoundEvent hurtSound;
    private final SoundEvent deathSound;
    private final DangerBehavior dangerBehavior;

    HumanoidRace(Identifier texture, SoundEvent ambientSound, SoundEvent hurtSound,
                 SoundEvent deathSound, DangerBehavior dangerBehavior) {
        this.texture = texture;
        this.ambientSound = ambientSound;
        this.hurtSound = hurtSound;
        this.deathSound = deathSound;
        this.dangerBehavior = dangerBehavior;
    }

    /** Безпечно знаходить расу за номером; при помилці повертає HUMAN. */
    public static HumanoidRace fromOrdinal(int ordinal) {
        HumanoidRace[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : HUMAN;
    }

    /** Безпечно знаходить расу за назвою (без урахування регістру); при помилці повертає HUMAN. */
    public static HumanoidRace fromName(String name) {
        for (HumanoidRace race : values()) {
            if (race.name().equalsIgnoreCase(name)) {
                return race;
            }
        }
        return HUMAN;
    }

    /** Повертає текстуру сутності. */
    public Identifier getTexture() {
        return texture;
    }

    /** Повертає поточне значення властивості. */
    public SoundEvent getAmbientSound() {
        return ambientSound;
    }

    /** Повертає поточне значення властивості. */
    public SoundEvent getHurtSound() {
        return hurtSound;
    }

    /** Повертає поточне значення властивості. */
    public SoundEvent getDeathSound() {
        return deathSound;
    }

    /** Повертає поточне значення властивості. */
    public DangerBehavior getDangerBehavior() {
        return dangerBehavior;
    }

    public enum DangerBehavior {
        FLEE,
        FIGHT
    }
}

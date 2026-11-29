package hik1tka.risen_races.entity.zombie;

import hik1tka.risen_races.RisenRaces;
import hik1tka.risen_races.entity.humanoid.HumanoidType;
import hik1tka.risen_races.entity.zombie.goal.BabyMountGoal;
import hik1tka.risen_races.entity.humanoid.HumanoidEntity;
import hik1tka.risen_races.entity.humanoid.rynar.RynarEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.mob.ZombieVillagerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Зомбі-ринар - за тим самим принципом, що утопець (ZombifiedHumanDrownedEntity):
 * успадковуємо ВАНІЛЬНОГО ZombieVillagerEntity напряму, а не наш
 * ZombifiedHumanEntity. Причина та сама - вся "поведінка зомбі-жителя"
 * (звуки ENTITY_ZOMBIE_VILLAGER_*, AI, конвертаційна анімація/таймер лікування
 * золотим яблуком+слабкістю у ваніллі теж технічно є, хоч ми лікуємо інакше -
 * через PURIFICATION) живе у самому класі ZombieVillagerEntity - успадкування
 * дає це БЕЗКОШТОВНО, без жодного дубльованого коду.
 *
 * ВАЖЛИВО: на відміну від HumanEntity, Ринар не має біомних підваріантів -
 * один клас на всі випадки (немає аналога кадавр/утопець), тому тут нема
 * нічого схожого на ZombieVariantHelper - просто один ZOMBIFIED_RYNAR.
 *
 * Стать/професія/пам'ять/лікування - той самий дубль-патерн, що в
 * ZombifiedHumanDrownedEntity, за контрактом IZombifiedHuman (спільного
 * предка з нашими полями нема - Java не дає множинного спадкування).
 *
 * TODO (свідомо не зробив зараз, "швиденько" означало базову версію):
 * текстура одягу/капелюха за професією НЕ підв'язана до ванільного
 * VillagerData (наш профешн - просто String на HumanoidEntity, не
 * net.minecraft.village.VillagerProfession) - зомбі-ринар рендериться як
 * "звичайний" зомбі-житель без професійного одягу. Якщо треба одяг за
 * професією - можна замапити наші рядки ("farmer","butcher" і т.д. - вони
 * майже 1:1 збігаються з ідентифікаторами ванільних VillagerProfession) на
 * VillagerData і виставляти через setVillagerData() при конвертації/лікуванні.
 */
public class ZombifiedRynarEntity extends ZombieVillagerEntity implements IZombifiedHuman {

    public static final EntityType<ZombifiedRynarEntity> ZOMBIFIED_RYNAR = Registry.register(
            Registries.ENTITY_TYPE,
            new Identifier(RisenRaces.MOD_ID, "zombified_rynar"),
            FabricEntityTypeBuilder.create(SpawnGroup.MONSTER, ZombifiedRynarEntity::new)
                    .dimensions(EntityDimensions.changing(0.6f, 1.95f))
                    .build()
    );

    private static final TrackedData<Boolean> IS_FEMALE =
            DataTracker.registerData(ZombifiedRynarEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<String> PROFESSION =
            DataTracker.registerData(ZombifiedRynarEntity.class, TrackedDataHandlerRegistry.STRING);
    private static final TrackedData<Byte> HUMANOID_TYPE =
            DataTracker.registerData(ZombifiedRynarEntity.class, TrackedDataHandlerRegistry.BYTE);

    private static final String[] PROFESSION_POOL = {
            "farmer", "butcher", "shepherd", "fisherman", "leatherworker", "cleric", "cartographer"
    };
    private static final float UNEMPLOYED_CHANCE = 0.4f;

    /** Той самий підхід до шансу лікування, що в ZombifiedHumanEntity/Drowned. */
    private static final float ASSUMED_MAX_DIFFICULTY = 6.75f;
    private static final float CURE_CHANCE_AT_MIN_DIFFICULTY = 0.35f;
    private static final float CURE_CHANCE_AT_MAX_DIFFICULTY = 0.10f;

    @Nullable
    private NbtCompound npcMemory;

    /**
     * .add(EntityAttributes.ZOMBIE_SPAWN_REINFORCEMENTS, 0.0) тут одразу -
     * саме цей атрибут, успадкований з ZombieEntity.createZombieAttributes(),
     * ламав утопця/кадавра (дублювання при ударі на Hard) - тут ставимо
     * фікс одразу, а не чекаємо, поки зловиш той самий баг ще раз.
     * ZombieVillagerEntity.createZombieVillagerAttributes() підтверджено
     * ВІДСУТНІЙ у твоєму Yarn мапінгу (компілятор це показав) - тому тут
     * саме ZombieEntity.createZombieAttributes(), без варіантів.
     */
    public static DefaultAttributeContainer.Builder createZombifiedRynarAttributes() {
        // ZombieVillagerEntity.createZombieVillagerAttributes() не існує в
        // цьому Yarn мапінгу (перевірено компіляцією) - запасний варіант,
        // як і планувалось: базові атрибути звичайного зомбі.
        return ZombieEntity.createZombieAttributes()
                .add(EntityAttributes.ZOMBIE_SPAWN_REINFORCEMENTS, 0.0);
    }

    /** Дитина-зомбі може осідлати дрібних мобів та дорослих зомбі. */
    @Override
    protected void initGoals() {
        super.initGoals();
        this.goalSelector.add(3, new BabyMountGoal(this));
    }

    @Override
    public Identifier getLootTableId() {
        return EntityType.ZOMBIE_VILLAGER.getLootTableId();
    }

    // ВАЖЛИВО: на відміну від DrownedEntity, конструктор ZombieVillagerEntity
    // вимагає РІВНО EntityType<? extends ZombieVillagerEntity> - ширший
    // EntityType<? extends ZombieEntity> (як у Drowned) тут не компілюється.
    public ZombifiedRynarEntity(EntityType<? extends ZombieVillagerEntity> entityType, World world) {
        super(entityType, world);
    }

    /**
     * Природний спавн (мобспавнер тощо) - той самий принцип, що в усіх
     * інших ZombifiedXxx: ENTITY_LOAD-заміна (ModZombieReplacement) НЕ
     * проходить через initialize(), тому для дикого спавну рандомізація
     * тут, а для конвертації з живого Ринара - вручну в RynarEntity.
     */
    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason spawnReason,
                                 @Nullable EntityData entityData, @Nullable NbtCompound entityNbt) {
        this.rollRandomSpawnData();
        return super.initialize(world, difficulty, spawnReason, entityData, entityNbt);
    }

    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        this.dataTracker.startTracking(IS_FEMALE, false);
        this.dataTracker.startTracking(PROFESSION, "none");
        this.dataTracker.startTracking(HUMANOID_TYPE, HumanoidType.PLAINS.getId());
    }

    // ---------- IZombifiedHuman: стать / професія / пам'ять ----------

    @Override
    public boolean isFemale() {
        return this.dataTracker.get(IS_FEMALE);
    }

    @Override
    public void setFemale(boolean female) {
        this.dataTracker.set(IS_FEMALE, female);
    }

    @Override
    public String getProfession() {
        return this.dataTracker.get(PROFESSION);
    }

    @Override
    public void setProfession(String profession) {
        this.dataTracker.set(PROFESSION, profession);
    }

    /** Тип (біомний вигляд) зомбі; береться від живої істоти при перетворенні. */
    @Override
    public HumanoidType getHumanoidType() {
        return HumanoidType.fromId(this.dataTracker.get(HUMANOID_TYPE));
    }

    @Override
    public void setHumanoidType(HumanoidType type) {
        this.dataTracker.set(HUMANOID_TYPE, type.getId());
    }

    @Nullable
    @Override
    public NbtCompound getNpcMemory() {
        return this.npcMemory;
    }

    @Override
    public void setNpcMemory(@Nullable NbtCompound memory) {
        this.npcMemory = memory;
    }

    @Override
    public void rollRandomSpawnData() {
        setFemale(this.random.nextBoolean());
        setProfession(this.random.nextFloat() < UNEMPLOYED_CHANCE
                ? "none"
                : PROFESSION_POOL[this.random.nextInt(PROFESSION_POOL.length)]);
        // Зомбі без живого "попередника" (природний спавн, заміна ванільних) беруть тип біому.
        setHumanoidType(HumanoidType.fromBiome(this.getWorld().getBiome(this.getBlockPos())));
    }

    // ---------- NBT (ті самі ключі RisenIsFemale/RisenProfession/MD_NPC_Memory,
    // що в Human/Husk/Drowned - один формат пам'яті для всіх рас) ----------

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("RisenIsFemale", isFemale());
        nbt.putString("RisenProfession", getProfession());
        nbt.putByte("RisenHumanoidType", getHumanoidType().getId());
        if (npcMemory != null) {
            nbt.put("MD_NPC_Memory", npcMemory);
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("RisenIsFemale")) setFemale(nbt.getBoolean("RisenIsFemale"));
        if (nbt.contains("RisenProfession")) setProfession(nbt.getString("RisenProfession"));
        if (nbt.contains("RisenHumanoidType")) setHumanoidType(HumanoidType.fromId(nbt.getByte("RisenHumanoidType")));
        if (nbt.contains("MD_NPC_Memory")) npcMemory = nbt.getCompound("MD_NPC_Memory");
    }

    // ---------- Звук / пітч (той самий гендерний твік, що в інших варіантах) ----------

    @Override
    public float getSoundPitch() {
        if (this.isBaby()) {
            return (this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.5F;
        }
        float base = super.getSoundPitch();
        return isFemale() ? base * 1.15f : base * 0.9f;
    }

    // ---------- Лікування (той самий механізм, що в інших варіантах) ----------

    public float getCureChance(ServerWorld world) {
        float localDifficulty = world.getLocalDifficulty(this.getBlockPos()).getClampedLocalDifficulty();
        float t = MathHelper.clamp(localDifficulty / ASSUMED_MAX_DIFFICULTY, 0.0f, 1.0f);
        return MathHelper.lerp(t, CURE_CHANCE_AT_MIN_DIFFICULTY, CURE_CHANCE_AT_MAX_DIFFICULTY);
    }

    /**
     * Викликати, коли PURIFICATION-ефект добігає кінця (той самий контракт,
     * що в інших ZombifiedXxx - підключення окремим гоулом/тиком ще попереду).
     */
    public boolean tryCure(ServerWorld world) {
        if (world.getRandom().nextFloat() >= getCureChance(world)) {
            return false;
        }

        HumanoidEntity restored = createRestoredRynar(world);
        if (restored == null) return false;

        restored.refreshPositionAndAngles(this.getX(), this.getY(), this.getZ(), this.getYaw(), this.getPitch());
        world.spawnEntity(restored);
        this.discard();
        return true;
    }

    /**
     * На відміну від HumanEntity тут немає SkinID (у Ринара на базовому
     * HumanoidEntity немає такого поля) - відновлюємо лише стать/професію/
     * вік/ім'я, спільні для всіх гуманоїдних рас.
     */
    @Nullable
    private HumanoidEntity createRestoredRynar(ServerWorld world) {
        RynarEntity rynar = RynarEntity.RYNAR.create(world);
        if (rynar == null) return null;
        rynar.setHumanoidType(this.getHumanoidType());

        Random random = world.getRandom();
        if (npcMemory != null) {
            rynar.setFemale(npcMemory.getBoolean("WasFemale"));
            rynar.setProfession(npcMemory.contains("Profession") ? npcMemory.getString("Profession") : "none");
            rynar.setBreedingAge(npcMemory.getBoolean("IsBaby") ? -24000 : 0);
            String storedName = npcMemory.getString("StoredName");
            if (!storedName.isEmpty()) {
                rynar.setCustomName(Text.literal(storedName));
                rynar.setCustomNameVisible(true);
            }
        } else {
            rynar.setFemale(random.nextBoolean());
            rynar.setProfession("none");
        }
        return rynar;
    }
}

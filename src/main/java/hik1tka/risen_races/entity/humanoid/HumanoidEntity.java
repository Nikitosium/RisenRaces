package hik1tka.risen_races.entity.humanoid;

import hik1tka.risen_races.entity.humanoid.component.HumanoidInventoryComponent;
import hik1tka.risen_races.entity.humanoid.data.HumanoidData;
import hik1tka.risen_races.entity.humanoid.data.ProfessionDefinition;
import hik1tka.risen_races.entity.humanoid.goal.AcquireProfessionGoal;
import hik1tka.risen_races.entity.humanoid.goal.ConditionalGoal;
import hik1tka.risen_races.entity.humanoid.goal.FindMateGoal;
import hik1tka.risen_races.entity.humanoid.goal.PanicUntilSafeGoal;
import hik1tka.risen_races.entity.humanoid.goal.PickUpFoodGoal;
import hik1tka.risen_races.entity.humanoid.goal.RizenPiglinDefenseGoal;
import hik1tka.risen_races.util.VillageCapacityHelper;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;

import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.MerchantEntity;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;

import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.UUID;

public abstract class HumanoidEntity extends MerchantEntity {

    private static final TrackedData<Integer> RACE =
            DataTracker.registerData(HumanoidEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> IS_FEMALE =
            DataTracker.registerData(HumanoidEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<String> PROFESSION =
            DataTracker.registerData(HumanoidEntity.class, TrackedDataHandlerRegistry.STRING);
    private static final TrackedData<Byte> HUMANOID_TYPE =
            DataTracker.registerData(HumanoidEntity.class, TrackedDataHandlerRegistry.BYTE);

    public static final int INVENTORY_SIZE = HumanoidInventoryComponent.INVENTORY_SIZE;
    public static final int BREEDING_FOOD_REQUIREMENT =
            HumanoidInventoryComponent.BREEDING_FOOD_REQUIREMENT;

    private final HumanoidInventoryComponent inventory = new HumanoidInventoryComponent();

    /** Перевіряє, чи є предмет їжею для розмноження. */
    public static boolean isBreedingFood(Item item) {
        return HumanoidInventoryComponent.isBreedingFood(item);
    }

    @Nullable
    private BlockPos jobSite;

    private int breedingCooldown = 0;

    private int pendingBabies = 0;

    /** Скільки тіків треба пробути в "чужому" біомі, щоб змінити тип (400 тіків = 20 секунд). */
    private static final int TYPE_ADAPTATION_TICKS = 400;
    /** Як часто перевіряємо біом (раз на секунду). */
    private static final int TYPE_ADAPTATION_CHECK_INTERVAL = 20;

    @Nullable
    private HumanoidType adaptationTarget;
    private int adaptationTicks = 0;

    private long nextPendingBirthTick = -1L;

    @Nullable
    private UUID pendingPartnerUuid;

    public HumanoidEntity(EntityType<? extends MerchantEntity> entityType, World world) {
        super(entityType, world);
    }

    /** Створює потрібний обєкт або сутність. */
    public static DefaultAttributeContainer.Builder createHumanoidAttributes() {
        return MerchantEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 20.0D)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.27D)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48.0D)




                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 3.0D);
    }

    /** Реєструє синхронізовані дані сутності. */
    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        this.dataTracker.startTracking(RACE, HumanoidRace.HUMAN.ordinal());


        this.dataTracker.startTracking(IS_FEMALE, false);
        this.dataTracker.startTracking(PROFESSION, "none");
        this.dataTracker.startTracking(HUMANOID_TYPE, HumanoidType.PLAINS.getId());
    }

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason spawnReason,
                                 @Nullable EntityData entityData, @Nullable NbtCompound entityNbt) {
        this.setHumanoidType(HumanoidType.fromBiome(world.getBiome(this.getBlockPos())));
        return super.initialize(world, difficulty, spawnReason, entityData, entityNbt);
    }

    /** Повертає поточне значення властивості. */
    public HumanoidData getHumanoidData() {
        return new HumanoidData(
                this.getRace().name().toLowerCase(java.util.Locale.ROOT),
                this.isFemale(),
                this.getProfession(),
                1
        );
    }

    /** Повертає поточне значення властивості. */
    public String getProfession() {
        return this.dataTracker.get(PROFESSION);
    }

    /** Оновлює значення властивості. */
    public void setProfession(String professionId) {
        this.dataTracker.set(PROFESSION, professionId);
    }

    /** Повертає поточне значення властивості. */
    @Nullable
    public BlockPos getJobSite() {
        return jobSite;
    }

    /** Оновлює значення властивості. */
    public void setJobSite(BlockPos pos) {
        this.jobSite = pos;
    }

    /** Виконує дію компонента. */
    public void clearJobSite() {
        this.jobSite = null;
        setProfession("none");
    }

    /** Повертає поточне значення властивості. */
    public List<ProfessionDefinition> getAvailableProfessions() {
        return List.of();
    }

    /** Повертає внутрішній інвентар гуманоїда. */
    public SimpleInventory getInventory() {
        return this.inventory.getInventory();
    }

    /** Перевіряє поточну умову. */
    @Override
    public boolean canPickUpLoot() {
        return true;
    }

    /** Перевіряє, чи може гуманоїд підібрати цей предмет. */
    @Override
    public boolean canGather(ItemStack stack) {
        return inventory.canGather(stack);
    }

    /** Підбирає предмет у внутрішній інвентар. */
    @Override
    protected void loot(net.minecraft.entity.ItemEntity item) {
        ItemStack stack = item.getStack();
        if (!canGather(stack)) {
            return;
        }

        int pickedUp = inventory.pickup(stack);
        if (pickedUp > 0) {
            this.sendPickup(item, pickedUp);
        }

        if (stack.isEmpty()) {
            item.discard();
        } else {
            item.setStack(stack);
        }
    }

    /** Повертає сумарну поживну цінність їжі в інвентарі. */
    public int getFoodValueInInventory() {
        return inventory.getFoodValue();
    }

    /** Перевіряє, чи достатньо їжі для розмноження. */
    public boolean hasEnoughFoodToBreed() {
        return inventory.hasEnoughFood();
    }

    /** Повертає кількість одиниць їжі в інвентарі. */
    public int getTotalFoodItemCount() {
        return inventory.getTotalFoodItemCount();
    }

    /** Приймає подаровану їжу; повертає залишок, який не помістився. */
    public ItemStack receiveFoodGift(ItemStack stack) {
        return inventory.receiveFoodGift(stack);
    }

    /** Передає один предмет їжі іншому гуманоїду. */
    public boolean shareOneFoodItemWith(HumanoidEntity other) {
        return inventory.shareOneFoodItemWith(other.inventory);
    }

    /** Споживає їжу для розмноження та повертає кількість дитинчат. */
    private int consumeBreedingFoodAndGetBabies() {
        return inventory.consumeBreedingFoodAndGetBabies();
    }

    /** Повертає поточне значення властивості. */
    public float getHatYOffset() {
        return 0.0F;
    }

    /** Повертає поточне значення властивості. */
    public HumanoidRace getRace() {
        return HumanoidRace.fromOrdinal(this.dataTracker.get(RACE));
    }

    /** Оновлює значення властивості. */
    public void setRace(HumanoidRace race) {
        this.dataTracker.set(RACE, race.ordinal());
    }

    public HumanoidType getHumanoidType() {
        return HumanoidType.fromId(this.dataTracker.get(HUMANOID_TYPE));
    }

    public void setHumanoidType(HumanoidType humanoidType) {
        this.dataTracker.set(HUMANOID_TYPE, humanoidType.getId());
    }

    /** Перевіряє поточну умову. */
    public boolean isFemale() {
        return this.dataTracker.get(IS_FEMALE);
    }

    /** Оновлює значення властивості. */
    public void setFemale(boolean female) {
        this.dataTracker.set(IS_FEMALE, female);
    }

    /** Перевіряє поточну умову. */
    public boolean isBreedingReady() {
        return breedingCooldown <= 0;
    }

    /** Повертає поточне значення властивості. */
    @Override
    public float getSoundPitch() {
        if (this.isBaby()) {
            return (this.random.nextFloat() - this.random.nextFloat()) * 0.2F + 1.5F;
        }
        return super.getSoundPitch();
    }

    /** Виконує дію компонента. */
    public void resetBreedingCooldown() {

        this.breedingCooldown = 6000;
    }

    /** Перевіряє поточну умову. */
    public boolean canBreedWith(HumanoidEntity other) {
        if (other == this) return false;
        if (this.getRace() != other.getRace()) return false;
        if (this.isFemale() == other.isFemale()) return false;
        if (!this.isBreedingReady() || !other.isBreedingReady()) return false;
        return this.hasEnoughFoodToBreed() && other.hasEnoughFoodToBreed();
    }

    /** Виконує дію компонента. */
    public void breedWith(HumanoidEntity partner) {
        if (!(this.getWorld() instanceof ServerWorld serverWorld)) return;
        if (!canBreedWith(partner)) return;

        int babiesFromThis = this.consumeBreedingFoodAndGetBabies();
        int babiesFromPartner = partner.consumeBreedingFoodAndGetBabies();
        int requestedBabies = Math.max(babiesFromThis, babiesFromPartner);

        int babyCount = VillageCapacityHelper.capBabyCount(this, requestedBabies);

        for (int i = 0; i < babyCount; i++) {
            spawnOneBaby(serverWorld, partner);
        }

        this.resetBreedingCooldown();
        partner.resetBreedingCooldown();

        int shortfall = requestedBabies - babyCount;
        if (shortfall > 0) {



            queuePendingBabies(shortfall, partner);




            VillageCapacityHelper.announceQueuedBirths(this, shortfall);
        } else {



            VillageCapacityHelper.announceIfFull(this);
        }
    }

    private void spawnOneBaby(ServerWorld serverWorld, @Nullable HumanoidEntity partner) {
        HumanoidEntity baby = (HumanoidEntity) getType().create(serverWorld);
        if (baby == null) return;

        baby.setRace(this.getRace());
        baby.setFemale(this.random.nextBoolean());
        baby.setHumanoidType(partner != null && this.random.nextBoolean()
                ? partner.getHumanoidType()
                : this.getHumanoidType());

        baby.setBreedingAge(-24000);

        double offsetX = (this.random.nextDouble() - 0.5D) * 1.5D;
        double offsetZ = (this.random.nextDouble() - 0.5D) * 1.5D;
        baby.refreshPositionAndAngles(this.getX() + offsetX, this.getY(), this.getZ() + offsetZ, 0.0F, 0.0F);

        onBabyCreated(baby);
        serverWorld.spawnEntityAndPassengers(baby);
    }

    private void queuePendingBabies(int count, HumanoidEntity partner) {
        boolean wasEmpty = this.pendingBabies <= 0;
        this.pendingBabies += count;
        this.pendingPartnerUuid = partner.getUuid();
        if (wasEmpty) {
            scheduleNextPendingBirthAttempt(true);
        }
    }

    private void scheduleNextPendingBirthAttempt(boolean successfulLastAttempt) {
        long now = this.getWorld().getTime();
        if (successfulLastAttempt) {

            this.nextPendingBirthTick = now + 18000L + this.random.nextInt(12000);
        } else {
            this.nextPendingBirthTick = now + 600L + this.random.nextInt(1200);
        }
    }

    /** Обробляє подію життєвого циклу. */
    protected void onBabyCreated(HumanoidEntity baby) {
    }

    private boolean isFleeRace() {
        return switch (getRace().getDangerBehavior()) {
            case FLEE -> true;
            case FIGHT -> false;
        };
    }

    private boolean isFightRace() {
        return !isFleeRace();
    }

    /** Налаштовує цілі поведінки. */
    @Override
    protected void initGoals() {
        super.initGoals();
        GoalSelector goals = this.goalSelector;
        goals.add(3, new FindMateGoal(this));
        goals.add(3, new PickUpFoodGoal(this));
        goals.add(3, new AcquireProfessionGoal(this));
        goals.add(4, new hik1tka.risen_races.entity.humanoid.goal.ShareFoodGoal(this));
        goals.add(6, new WanderAroundFarGoal(this, 0.6D));
        goals.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 8.0F));
        goals.add(8, new LookAroundGoal(this));
        goals.add(1, new ConditionalGoal(
                new PanicUntilSafeGoal(this, 1.3D, 5),
                this::isFleeRace));

        goals.add(1, new ConditionalGoal(
                new FleeEntityGoal<>(this, HostileEntity.class, 8.0F, 1.0D, 1.2D),
                this::isFleeRace));


        goals.add(1, new ConditionalGoal(
                new RizenPiglinDefenseGoal(this),
                this::isFightRace));

        goals.add(2, new ConditionalGoal(
                new MeleeAttackGoal(this, 1.2D, false),
                this::isFightRace));
    }

    /** Повертає поточне значення властивості. */
    @Override
    protected SoundEvent getAmbientSound() {
        return getRace().getAmbientSound();
    }

    /** Повертає поточне значення властивості. */
    @Override
    protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource source) {
        return getRace().getHurtSound();
    }

    /** Повертає поточне значення властивості. */
    @Override
    protected SoundEvent getDeathSound() {
        return getRace().getDeathSound();
    }

    /** Зберігає стан у NBT. */
    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putString("RaceName", getRace().name());
        nbt.putBoolean("IsFemale", isFemale());
        nbt.putInt("BreedingCooldown", breedingCooldown);
        nbt.putInt("PendingBabies", pendingBabies);
        if (pendingBabies > 0) {
            nbt.putLong("NextPendingBirthTick", nextPendingBirthTick);
        }
        if (pendingPartnerUuid != null) {
            nbt.putUuid("PendingPartnerUuid", pendingPartnerUuid);
        }
        nbt.putByte("HumanoidType", getHumanoidType().getId());
        nbt.putString("Profession", getProfession());
        if (jobSite != null) {
            nbt.put("JobSite", net.minecraft.nbt.NbtHelper.fromBlockPos(jobSite));
        }

        nbt.put("HumanoidInventory", inventory.writeNbt());
    }

    /** Відновлює стан з NBT. */
    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("RaceName", net.minecraft.nbt.NbtElement.STRING_TYPE)) {
            setRace(HumanoidRace.fromName(nbt.getString("RaceName")));
        } else if (nbt.contains("Race")) {
            // Старі збереження: раса записана числом.
            setRace(HumanoidRace.fromOrdinal(nbt.getInt("Race")));
        }
        if (nbt.contains("IsFemale")) {
            setFemale(nbt.getBoolean("IsFemale"));
        }
        if (nbt.contains("HumanoidType")) {
            setHumanoidType(HumanoidType.fromId(nbt.getByte("HumanoidType")));
        }
        if (nbt.contains("Profession")) {
            setProfession(nbt.getString("Profession"));
        }
        if (nbt.contains("JobSite")) {
            this.jobSite = net.minecraft.nbt.NbtHelper.toBlockPos(nbt.getCompound("JobSite"));
        }
        this.breedingCooldown = nbt.getInt("BreedingCooldown");
        this.pendingBabies = nbt.getInt("PendingBabies");
        this.nextPendingBirthTick = this.pendingBabies > 0 && nbt.contains("NextPendingBirthTick")
                ? nbt.getLong("NextPendingBirthTick")
                : -1L;
        this.pendingPartnerUuid = nbt.containsUuid("PendingPartnerUuid")
                ? nbt.getUuid("PendingPartnerUuid")
                : null;

        if (nbt.contains("HumanoidInventory")) {
            inventory.readNbt(nbt.getCompound("HumanoidInventory"));
        }
    }

    /** Оновлює стан сутності щотік. */
    @Override
    public void tick() {
        super.tick();
        if (!getWorld().isClient()) {
            if (breedingCooldown > 0) {
                breedingCooldown--;
            }

            tickTypeAdaptation();

            if (pendingBabies > 0 && getWorld() instanceof ServerWorld pendingBirthWorld
                    && getWorld().getTime() >= nextPendingBirthTick) {
                if (VillageCapacityHelper.getAvailableRoom(this) > 0) {
                    HumanoidEntity partner = null;
                    if (pendingPartnerUuid != null) {
                        net.minecraft.entity.Entity entity = pendingBirthWorld.getEntity(pendingPartnerUuid);
                        if (entity instanceof HumanoidEntity humanoid && humanoid.isAlive()) {
                            partner = humanoid;
                        }
                    }
                    spawnOneBaby(pendingBirthWorld, partner);
                    pendingBabies--;


                    VillageCapacityHelper.announceIfFull(this);
                    if (pendingBabies > 0) {
                        scheduleNextPendingBirthAttempt(true);
                    } else {
                        nextPendingBirthTick = -1L;
                        pendingPartnerUuid = null;
                    }
                } else {


                    scheduleNextPendingBirthAttempt(false);
                }
            }

            if (jobSite != null && this.age % 20 == 0
                    && getWorld() instanceof ServerWorld serverWorld) {
                boolean stillValid = getAvailableProfessions().stream()
                        .filter(p -> p.id().equals(getProfession()))
                        .findFirst()
                        .map(p -> serverWorld.getPointOfInterestStorage().test(jobSite, p.workstationPredicate()))
                        .orElse(false);
                if (!stillValid) {
                    clearJobSite();
                }
            }
        }
    }

    /**
     * Живі гуманоїди (люди, ринари, піглін) змінюють тип, якщо 20 секунд поспіль
     * стоять у біомі протилежної температури (див. HumanoidType.shouldAdaptTo).
     * Перевірка раз на секунду, зі зсувом за id сутності, щоб не всі працювали в один тік.
     * Зомбі цього не роблять: їхній тип фіксується в момент перетворення.
     */
    private void tickTypeAdaptation() {
        if ((this.age + this.getId()) % TYPE_ADAPTATION_CHECK_INTERVAL != 0) return;

        HumanoidType local = HumanoidType.fromBiome(getWorld().getBiome(getBlockPos()));
        if (!getHumanoidType().shouldAdaptTo(local)) {
            adaptationTarget = null;
            adaptationTicks = 0;
            return;
        }

        if (adaptationTarget != local) {
            // Місцевий тип змінився (наприклад, з савани в пустелю): відлік іде заново.
            adaptationTarget = local;
            adaptationTicks = 0;
        }

        adaptationTicks += TYPE_ADAPTATION_CHECK_INTERVAL;
        if (adaptationTicks >= TYPE_ADAPTATION_TICKS) {
            setHumanoidType(local);
            adaptationTarget = null;
            adaptationTicks = 0;
        }
    }

    /** Виконує дію компонента. */
    @Override
    protected void fillRecipes() {
    }

    /** Перевіряє поточну умову. */
    @Override
    public boolean isClient() {
        return this.getWorld().isClient();
    }
}

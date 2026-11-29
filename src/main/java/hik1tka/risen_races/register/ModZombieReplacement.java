package hik1tka.risen_races.register;

import hik1tka.risen_races.entity.zombie.IZombifiedHuman;
import hik1tka.risen_races.entity.zombie.ZombifiedHumanDrownedEntity;
import hik1tka.risen_races.entity.zombie.ZombifiedHumanHuskEntity;
import hik1tka.risen_races.entity.zombie.ZombifiedRynarEntity;
import hik1tka.risen_races.util.ZombieVariant;
import hik1tka.risen_races.util.ZombieVariantHelper;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.DrownedEntity;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.mob.ZombieVillagerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;

import java.util.ArrayList;
import java.util.List;

/**
 * Замінює ванільних зомбі на зомбі-версії рас мода.
 *
 * Заміна відкладається до кінця поточного тіку сервера: спавнити нову сутність
 * просто всередині події ENTITY_LOAD небезпечно (сутність ще не повністю додана у світ).
 */
public class ModZombieReplacement {

    private static final List<Runnable> PENDING = new ArrayList<>();

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            // Порівнюємо точний клас, щоб не чіпати чужі підкласи зомбі з інших модів
            // і самих замінників (вони теж ZombieEntity, але інших класів).
            Class<?> type = entity.getClass();
            boolean replaceable = type == ZombieEntity.class
                    || type == HuskEntity.class
                    || type == DrownedEntity.class
                    || type == ZombieVillagerEntity.class;

            if (replaceable) {
                ZombieEntity original = (ZombieEntity) entity;
                PENDING.add(() -> replace(original, world));
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (PENDING.isEmpty()) return;

            List<Runnable> batch = new ArrayList<>(PENDING);
            PENDING.clear();
            batch.forEach(Runnable::run);
        });
    }

    private static void replace(ZombieEntity original, ServerWorld world) {
        // Сутність могла зникнути (вивантажився чанк, вбили) поки чекала черги.
        if (original.isRemoved() || !original.isAlive() || original.getWorld() != world) return;
        // Не чіпаємо наїзників (курча-жокей тощо), щоб не ламати пару.
        if (original.hasVehicle() || original.hasPassengers()) return;

        ZombieEntity replacement = createReplacement(original, world);
        if (replacement == null) return;

        copyState(original, replacement);

        if (replacement instanceof IZombifiedHuman zombified) {
            zombified.rollRandomSpawnData();
        }

        original.discard();
        world.spawnEntity(replacement);
    }

    private static ZombieEntity createReplacement(ZombieEntity original, ServerWorld world) {
        Class<?> type = original.getClass();

        if (type == ZombieEntity.class) {
            ZombieVariant variant = ZombieVariantHelper.resolveVariant(world, original);
            return ZombieVariantHelper.create(world, variant);
        }
        if (type == HuskEntity.class) {
            return ZombifiedHumanHuskEntity.ZOMBIFIED_HUMAN_HUSK.create(world);
        }
        if (type == DrownedEntity.class) {
            return ZombifiedHumanDrownedEntity.ZOMBIFIED_HUMAN_DROWNED.create(world);
        }
        if (type == ZombieVillagerEntity.class) {
            // Ринар не має біомних підваріантів: один клас на всі випадки.
            return ZombifiedRynarEntity.ZOMBIFIED_RYNAR.create(world);
        }
        return null;
    }

    /** Переносить зі старого зомбі все, що гравець міг помітити: позицію, речі, ім'я, вік, здоров'я. */
    private static void copyState(ZombieEntity from, ZombieEntity to) {
        to.refreshPositionAndAngles(from.getX(), from.getY(), from.getZ(), from.getYaw(), from.getPitch());

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = from.getEquippedStack(slot);
            if (!stack.isEmpty()) {
                to.equipStack(slot, stack.copy());
            }
        }

        if (from.hasCustomName()) {
            to.setCustomName(from.getCustomName());
            to.setCustomNameVisible(from.isCustomNameVisible());
        }

        to.setBaby(from.isBaby());

        if (from.isPersistent()) {
            to.setPersistent();
        }

        to.setHealth(Math.min(from.getHealth(), to.getMaxHealth()));
    }
}

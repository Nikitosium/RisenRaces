package hik1tka.risen_races.entity.humanoid.goal;

import hik1tka.risen_races.entity.humanoid.HumanoidEntity;
import hik1tka.risen_races.util.VillageCapacityHelper;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.util.math.Box;

import java.util.EnumSet;
import java.util.List;

public class FindMateGoal extends Goal {

    private static final double SEARCH_RADIUS = 8.0D;
    private static final double BREED_DISTANCE_SQ = 3.0D * 3.0D;

    /** Пауза (у тіках) після того, як у селі нема місця. */
    private static final int NO_ROOM_COOLDOWN = 100;
    /** Пауза (у тіках) після того, як поруч не знайшлося партнера. */
    private static final int NO_PARTNER_COOLDOWN = 40;

    private final HumanoidEntity self;
    private HumanoidEntity target;
    private int searchCooldown = 0;

    public FindMateGoal(HumanoidEntity self) {
        this.self = self;
        this.setControls(EnumSet.of(Control.MOVE));
    }

    @Override
    public boolean canStart() {
        // canStart викликається майже щотіка, тому спершу найдешевші перевірки,
        // а дорогі (пошук ліжок і сутностей) лише коли вони справді потрібні.
        if (searchCooldown > 0) {
            searchCooldown--;
            return false;
        }
        if (!self.isBreedingReady()) return false;
        if (!self.hasEnoughFoodToBreed()) return false;

        if (!VillageCapacityHelper.hasRoomToBreed(self)) {
            searchCooldown = NO_ROOM_COOLDOWN;
            return false;
        }

        Box box = self.getBoundingBox().expand(SEARCH_RADIUS);
        List<HumanoidEntity> candidates = self.getWorld().getEntitiesByClass(
                HumanoidEntity.class, box, self::canBreedWith);

        if (candidates.isEmpty()) {
            searchCooldown = NO_PARTNER_COOLDOWN;
            return false;
        }

        target = candidates.get(self.getRandom().nextInt(candidates.size()));
        return true;
    }

    @Override
    public boolean shouldContinue() {
        return target != null && target.isAlive() && self.canBreedWith(target) && self.isBreedingReady();
    }

    @Override
    public void tick() {
        if (target == null) return;

        self.getNavigation().startMovingTo(target, 0.6D);

        if (self.squaredDistanceTo(target) <= BREED_DISTANCE_SQ) {
            self.breedWith(target);
            target = null;
        }
    }

    @Override
    public void stop() {
        target = null;
    }
}


package hik1tka.risen_races.entity.humanoid.component;

import net.minecraft.inventory.Inventories;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.collection.DefaultedList;

import java.util.Map;

public final class HumanoidInventoryComponent {

    public static final int INVENTORY_SIZE = 8;
    public static final int BREEDING_FOOD_REQUIREMENT = 12;

    private final SimpleInventory inventory =
            new SimpleInventory(INVENTORY_SIZE);

    private record FoodInfo(int points, int babies) {}

    private static final Map<Item, FoodInfo> BREEDING_FOOD_VALUES = Map.ofEntries(
            Map.entry(Items.BREAD, new FoodInfo(4, 1)),
            Map.entry(Items.POTATO, new FoodInfo(1, 1)),
            Map.entry(Items.CARROT, new FoodInfo(1, 1)),
            Map.entry(Items.BEETROOT, new FoodInfo(1, 1)),
            Map.entry(Items.CHICKEN, new FoodInfo(6, 1)),
            Map.entry(Items.COOKED_CHICKEN, new FoodInfo(12, 1)),
            Map.entry(Items.BEEF, new FoodInfo(12, 1)),
            Map.entry(Items.COOKED_BEEF, new FoodInfo(24, 2)),
            Map.entry(Items.PORKCHOP, new FoodInfo(12, 1)),
            Map.entry(Items.COOKED_PORKCHOP, new FoodInfo(24, 2)),
            Map.entry(Items.PUMPKIN_PIE, new FoodInfo(12, 1)),
            Map.entry(Items.GOLDEN_CARROT, new FoodInfo(32, 3)),
            Map.entry(Items.GOLDEN_APPLE, new FoodInfo(32, 3)),
            Map.entry(Items.ENCHANTED_GOLDEN_APPLE, new FoodInfo(48, 4))
    );

    public SimpleInventory getInventory() {
        return inventory;
    }

    public static boolean isBreedingFood(Item item) {
        return BREEDING_FOOD_VALUES.containsKey(item);
    }

    public boolean canGather(ItemStack stack) {
        if (!isBreedingFood(stack.getItem())) {
            return false;
        }

        for (int i = 0; i < inventory.size(); i++) {
            ItemStack slot = inventory.getStack(i);

            if (slot.isEmpty()) {
                return true;
            }

            if (ItemStack.canCombine(slot, stack)
                    && slot.getCount() < slot.getMaxCount()) {
                return true;
            }
        }

        return false;
    }

    /**
     * Переміщує предмети зі стеку у внутрішній інвентар.
     * Переданий ItemStack змінюється безпосередньо.
     *
     * @return кількість підібраних предметів
     */
    public int pickup(ItemStack stack) {
        int pickedUp = 0;

        for (int i = 0; i < inventory.size() && !stack.isEmpty(); i++) {
            ItemStack slot = inventory.getStack(i);

            if (slot.isEmpty()) {
                int amount = stack.getCount();
                inventory.setStack(i, stack.split(amount));
                pickedUp += amount;

            } else if (ItemStack.canCombine(slot, stack)) {
                int space = slot.getMaxCount() - slot.getCount();
                int amount = Math.min(space, stack.getCount());

                if (amount > 0) {
                    slot.increment(amount);
                    stack.decrement(amount);
                    pickedUp += amount;
                }
            }
        }

        return pickedUp;
    }

    public int getFoodValue() {
        int total = 0;

        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            FoodInfo info = BREEDING_FOOD_VALUES.get(stack.getItem());

            if (info != null) {
                total += info.points() * stack.getCount();
            }
        }

        return total;
    }

    public boolean hasEnoughFood() {
        return getFoodValue() >= BREEDING_FOOD_REQUIREMENT;
    }

    public int getTotalFoodItemCount() {
        int total = 0;

        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);

            if (isBreedingFood(stack.getItem())) {
                total += stack.getCount();
            }
        }

        return total;
    }

    public ItemStack receiveFoodGift(ItemStack stack) {
        for (int i = 0; i < inventory.size() && !stack.isEmpty(); i++) {
            ItemStack slot = inventory.getStack(i);

            if (slot.isEmpty()) {
                inventory.setStack(i, stack.split(stack.getCount()));

            } else if (ItemStack.canCombine(slot, stack)) {
                int space = slot.getMaxCount() - slot.getCount();
                int amount = Math.min(space, stack.getCount());

                if (amount > 0) {
                    slot.increment(amount);
                    stack.decrement(amount);
                }
            }
        }

        return stack;
    }

    public boolean shareOneFoodItemWith(HumanoidInventoryComponent other) {
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);

            if (isBreedingFood(stack.getItem()) && stack.getCount() >= 2) {
                ItemStack gift = stack.copy();
                gift.setCount(1);

                ItemStack leftover = other.receiveFoodGift(gift);

                if (leftover.isEmpty()) {
                    stack.decrement(1);
                    return true;
                }
            }
        }

        return false;
    }

    public int consumeBreedingFoodAndGetBabies() {
        int remaining = BREEDING_FOOD_REQUIREMENT;
        int bestBabies = 1;

        for (int i = 0; i < inventory.size() && remaining > 0; i++) {
            ItemStack stack = inventory.getStack(i);
            FoodInfo info = BREEDING_FOOD_VALUES.get(stack.getItem());

            if (info == null || stack.isEmpty()) {
                continue;
            }

            while (remaining > 0 && !stack.isEmpty()) {
                stack.decrement(1);
                remaining -= info.points();
                bestBabies = Math.max(bestBabies, info.babies());
            }
        }

        return bestBabies;
    }

    public NbtCompound writeNbt() {
        DefaultedList<ItemStack> items =
                DefaultedList.ofSize(INVENTORY_SIZE, ItemStack.EMPTY);

        for (int i = 0; i < INVENTORY_SIZE; i++) {
            items.set(i, inventory.getStack(i));
        }

        NbtCompound nbt = new NbtCompound();
        Inventories.writeNbt(nbt, items);

        return nbt;
    }

    public void readNbt(NbtCompound nbt) {
        DefaultedList<ItemStack> items =
                DefaultedList.ofSize(INVENTORY_SIZE, ItemStack.EMPTY);

        Inventories.readNbt(nbt, items);

        for (int i = 0; i < items.size(); i++) {
            inventory.setStack(i, items.get(i));
        }
    }
}

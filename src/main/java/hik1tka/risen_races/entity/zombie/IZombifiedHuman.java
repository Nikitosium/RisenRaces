package hik1tka.risen_races.entity.zombie;

import hik1tka.risen_races.entity.humanoid.HumanoidType;
import net.minecraft.nbt.NbtCompound;
import org.jetbrains.annotations.Nullable;

public interface IZombifiedHuman {
    boolean isFemale();
    void setFemale(boolean female);
    String getProfession();
    void setProfession(String profession);
    @Nullable NbtCompound getNpcMemory();
    void setNpcMemory(@Nullable NbtCompound memory);
    void rollRandomSpawnData();
    boolean isBaby();
    HumanoidType getHumanoidType();
    void setHumanoidType(HumanoidType type);
}

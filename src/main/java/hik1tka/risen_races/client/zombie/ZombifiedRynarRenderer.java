package hik1tka.risen_races.client.zombie;

import hik1tka.risen_races.entity.zombie.ZombifiedRynarEntity;
import hik1tka.risen_races.mixin.BipedModelAccessor;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.ZombieVillagerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/**
 * ВИПРАВЛЕНО: ZombieVillagerEntityModel (звірено з реальним декомпільованим
 * класом, не за аналогією) успадковує BipedEntityModel, а НЕ
 * VillagerResemblingModel - у зомбі-жителя звичайна людська голова, носа як
 * у живого Ринара там узагалі немає в геометрії моделі (дивись
 * getTexturedModelData() - head/hat/body/arms/legs, нічого схожого на nose).
 * Тому тут BipedModelAccessor (той самий прийом, що в
 * ZombifiedHumanHuskRenderer/Drowned), а НЕ VillagerModelAccessor - руки
 * скейляться, носа скейлити нема чого.
 */
public class ZombifiedRynarRenderer extends MobEntityRenderer<ZombifiedRynarEntity, ZombieVillagerEntityModel<ZombifiedRynarEntity>> {

    private static final Identifier TEXTURE =
            new Identifier("minecraft", "textures/entity/zombie_villager/zombie_villager.png");

    private static final float FEMALE_ARM_SCALE = 0.82f;
    private static final float MALE_ARM_SCALE = 1.0f;

    public ZombifiedRynarRenderer(EntityRendererFactory.Context context) {
        super(context, new ZombieVillagerEntityModel<>(context.getPart(EntityModelLayers.ZOMBIE_VILLAGER)), 0.5F);
    }

    @Override
    public void render(ZombifiedRynarEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light) {
        BipedModelAccessor accessor = (BipedModelAccessor) this.getModel();
        ModelPart leftArm = accessor.getLeftArm();
        ModelPart rightArm = accessor.getRightArm();

        float armScale = entity.isFemale() ? FEMALE_ARM_SCALE : MALE_ARM_SCALE;
        leftArm.xScale = armScale;
        leftArm.zScale = armScale;
        rightArm.xScale = armScale;
        rightArm.zScale = armScale;

        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    @Override
    public Identifier getTexture(ZombifiedRynarEntity entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(ZombifiedRynarEntity entity, MatrixStack matrices, float amount) {
        if (entity.isBaby()) {
            matrices.scale(0.5F, 0.5F, 0.5F);
        }
    }
}
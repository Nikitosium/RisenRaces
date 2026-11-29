package hik1tka.risen_races.client.humanoid.rynar;

import hik1tka.risen_races.client.humanoid.LayerTextures;
import hik1tka.risen_races.entity.humanoid.rynar.RynarEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.VillagerResemblingModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/**
 * Шари Ринара, як у ванільного жителя: 1) основа (villager.png у RynarEntityRender),
 * 2) тип (ванільні textures/entity/villager/type), 3) професія (ванільні textures/entity/villager/profession).
 */
public class RynarClothingFeatureRenderer extends FeatureRenderer<RynarEntity, VillagerResemblingModel<RynarEntity>> {

    public RynarClothingFeatureRenderer(FeatureRendererContext<RynarEntity, VillagerResemblingModel<RynarEntity>> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, RynarEntity entity,
                       float limbAngle, float limbDistance, float tickDelta, float animationProgress,
                       float headYaw, float headPitch) {
        if (entity.isInvisible()) return;

        VillagerResemblingModel<RynarEntity> model = this.getContextModel();

        String profession = entity.getHumanoidData().getProfession();
        Identifier professionTexture = (!"none".equals(profession) && !entity.isBaby())
                ? LayerTextures.vanillaProfession(profession)
                : null;

        // 2) Тип. Капелюх типу (наприклад, снігова шапка) показуємо лише без професії,
        // бо капелюх професії його перекриває.
        model.setHatVisible(professionTexture == null);
        renderModel(model, LayerTextures.vanillaType(entity.getHumanoidType()),
                matrices, vertexConsumers, light, entity, 1.0F, 1.0F, 1.0F);
        model.setHatVisible(true);

        // 3) Професія (ванільна текстура).
        if (professionTexture != null) {
            renderModel(model, professionTexture, matrices, vertexConsumers, light, entity, 1.0F, 1.0F, 1.0F);
        }
    }
}

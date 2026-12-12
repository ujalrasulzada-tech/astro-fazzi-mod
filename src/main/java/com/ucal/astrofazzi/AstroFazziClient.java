package com.ucal.astrofazzi;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.Identifier;
public class AstroFazziClient implements ClientModInitializer {
private static final Identifier SKIN = Identifier.of("astrofazzi", "textures/entity/astro_fazzi.png");
@Override
public void onInitializeClient() {
EntityRendererRegistry.register(AstroFazziMod.AF_BOT, ctx ->
new BipedEntityRenderer<>(ctx, new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER), false), 0.5f) {
@Override
public Identifier getTexture(AstroFazziMod.AfBotEntity entity) {
return SKIN;
}
}
);
}
}
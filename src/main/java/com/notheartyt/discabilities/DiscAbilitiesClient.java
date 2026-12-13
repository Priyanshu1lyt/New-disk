package com.notheartyt.discabilities;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/** Client side: the flying disc is drawn like a thrown item, using the disc's own texture/model. */
public class DiscAbilitiesClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ModItems.THROWN_DISC, ThrownItemRenderer::new);
	}
}

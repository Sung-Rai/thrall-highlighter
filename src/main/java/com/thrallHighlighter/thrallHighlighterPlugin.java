/*
 * BSD 2-Clause License
 *
 * Copyright (c) 2026, Sung-Rai
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.thrallHighlighter;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import javax.inject.Inject;

import com.google.common.collect.ImmutableSet;
import com.google.inject.Provides;

import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Renderable;
import net.runelite.api.WorldView;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.gameval.NpcID;
import net.runelite.client.callback.RenderCallback;
import net.runelite.client.callback.RenderCallbackManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;
import net.runelite.client.util.ColorUtil;

@Slf4j
@PluginDescriptor(
	name = "Thrall Highlighter"
)
public class thrallHighlighterPlugin extends Plugin implements RenderCallback
{
	private static final Set<Integer> THRALL_IDS = ImmutableSet.of(
		NpcID.ARCEUUS_THRALL_GHOST_LESSER, NpcID.ARCEUUS_THRALL_SKELETON_LESSER, NpcID.ARCEUUS_THRALL_ZOMBIE_LESSER,  // Lesser Thrall (ghost, skeleton, zombie)
		NpcID.ARCEUUS_THRALL_GHOST_SUPERIOR, NpcID.ARCEUUS_THRALL_SKELETON_SUPERIOR, NpcID.ARCEUUS_THRALL_ZOMBIE_SUPERIOR,  // Superior Thrall (ghost, skeleton, zombie)
		NpcID.ARCEUUS_THRALL_GHOST_GREATER, NpcID.ARCEUUS_THRALL_SKELETON_GREATER, NpcID.ARCEUUS_THRALL_ZOMBIE_GREATER,   // Greater Thrall (ghost, skeleton, zombie)

		NpcID.THRALL_IMP_MAGIC_LESSER, NpcID.THRALL_IMP_MELEE_LESSER, NpcID.THRALL_IMP_RANGED_LESSER,  // Lesser Imp Thrall (magic, melee, ranged)
		NpcID.THRALL_IMP_MAGIC_SUPERIOR, NpcID.THRALL_IMP_MELEE_SUPERIOR, NpcID.THRALL_IMP_RANGED_SUPERIOR,  // Superior Imp Thrall (magic, melee, ranged)
		NpcID.THRALL_IMP_MAGIC_GREATER, NpcID.THRALL_IMP_MELEE_GREATER, NpcID.THRALL_IMP_RANGED_GREATER   // Greater Imp Thrall (magic, melee, ranged)
	);

	private static final Set<Integer> GHOST_THRALL_IDS = ImmutableSet.of(
		NpcID.ARCEUUS_THRALL_GHOST_LESSER, NpcID.ARCEUUS_THRALL_GHOST_SUPERIOR, NpcID.ARCEUUS_THRALL_GHOST_GREATER,
		NpcID.THRALL_IMP_MAGIC_LESSER, NpcID.THRALL_IMP_MAGIC_SUPERIOR, NpcID.THRALL_IMP_MAGIC_GREATER
	);

	private static final Set<Integer> SKELETON_THRALL_IDS = ImmutableSet.of(
		NpcID.ARCEUUS_THRALL_SKELETON_LESSER, NpcID.ARCEUUS_THRALL_SKELETON_SUPERIOR, NpcID.ARCEUUS_THRALL_SKELETON_GREATER,
		NpcID.THRALL_IMP_RANGED_LESSER, NpcID.THRALL_IMP_RANGED_SUPERIOR, NpcID.THRALL_IMP_RANGED_GREATER
	);

	private static final Set<Integer> ZOMBIE_THRALL_IDS = ImmutableSet.of(
		NpcID.ARCEUUS_THRALL_ZOMBIE_LESSER, NpcID.ARCEUUS_THRALL_ZOMBIE_SUPERIOR, NpcID.ARCEUUS_THRALL_ZOMBIE_GREATER,
		NpcID.THRALL_IMP_MELEE_LESSER, NpcID.THRALL_IMP_MELEE_SUPERIOR, NpcID.THRALL_IMP_MELEE_GREATER
	);



	@Inject
	private Client client;

	@Inject
	private thrallHighlighterConfig config;

	@Inject
	private RenderCallbackManager renderCallbackManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ModelOutlineRenderer modelOutlineRenderer;

	private final Set<NPC> activeThralls = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Map<NPC, Color> randomBaseColors = new IdentityHashMap<>();
	private final Map<NPC, Color> randomOutlineColors = new IdentityHashMap<>();
	private boolean rescanPending;

	private boolean hideThralls;
	private boolean outlineThralls;
	private boolean enableThrallTypeOverride;
	private boolean randomOutlineColor;
	private int outlineWidth;
	private int outlineOpacity;
	private Color outlineColor;
	private Color ghostThrallColor;
	private Color skeletonThrallColor;
	private Color zombieThrallColor;

	private final Overlay thrallOutlineOverlay = new Overlay()
	{
		{
			setPosition(OverlayPosition.DYNAMIC);
			setLayer(OverlayLayer.ABOVE_SCENE);
			setPriority(0.0f);
		}

		@Override
		public Dimension render(Graphics2D graphics)
		{
			if (!outlineThralls || rescanPending)
			{
				return null;
			}

			for (NPC npc : activeThralls)
			{
				if (!npc.isDead())
				{
					Color color;
					if (randomOutlineColor)
					{
						color = getRandomOutlineColor(npc);
					}
					else
					{
						color = enableThrallTypeOverride ? getThrallColor(npc) : outlineColor;
					}

					modelOutlineRenderer.drawOutline(npc, outlineWidth, color, 0);
				}
			}

			return null;
		}
	};

	@Override
	protected void startUp() throws Exception
	{
		updateConfig();
		rescanThralls();
		renderCallbackManager.register(this);
		overlayManager.add(thrallOutlineOverlay);
	}

	@Override
	protected void shutDown() throws Exception
	{
		renderCallbackManager.unregister(this);
		overlayManager.remove(thrallOutlineOverlay);
		clearThralls();
	}

	private void clearThralls()
	{
		activeThralls.clear();
		randomBaseColors.clear();
		randomOutlineColors.clear();
		rescanPending = true;
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged e)
	{
		switch (e.getGameState())
		{
			case LOADING:
				// Wait for the new scene's NPC list before drawing again.
				rescanPending = true;
				break;
			case LOGIN_SCREEN:
			case HOPPING:
				clearThralls();
				break;
			default:
				break;
		}
	}

	@Subscribe
	public void onGameTick(GameTick e)
	{
		if (rescanPending)
		{
			rescanThralls();
		}

		// Deaths and teleports can remove an NPC without a despawn event.
		if (!activeThralls.isEmpty() && activeThralls.removeIf(npc -> !isInScene(npc)))
		{
			pruneRandomColors();
		}
	}

	private void pruneRandomColors()
	{
		randomBaseColors.keySet().retainAll(activeThralls);
		randomOutlineColors.keySet().retainAll(activeThralls);
	}

	private boolean isInScene(NPC npc)
	{
		WorldView view = npc.getWorldView();
		// Both the world view and the NPC slot can be reused after a reload.
		return view != null && client.getWorldView(view.getId()) == view
			&& view.npcs().byIndex(npc.getIndex()) == npc
			&& THRALL_IDS.contains(npc.getId());
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged e)
	{
		if (e.getGroup().equals(thrallHighlighterConfig.GROUP))
		{
			updateConfig();
		}
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned e)
	{
		NPC npc = e.getNpc();
		if (THRALL_IDS.contains(npc.getId()))
		{
			activeThralls.add(npc);
		}
	}

	@Subscribe
	public void onNpcChanged(NpcChanged e)
	{
		NPC npc = e.getNpc();
		if (THRALL_IDS.contains(npc.getId()))
		{
			activeThralls.add(npc);
		}
		else
		{
			removeThrall(npc);
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned e)
	{
		removeThrall(e.getNpc());
	}

	private void removeThrall(NPC npc)
	{
		if (activeThralls.remove(npc))
		{
			randomBaseColors.remove(npc);
			randomOutlineColors.remove(npc);
		}
	}

	private void updateConfig()
	{
		hideThralls = config.hideThralls();
		outlineThralls = config.outlineThralls();
		enableThrallTypeOverride = config.enableThrallTypeOverride();
		outlineWidth = config.outlineWidth();

		boolean newRandomOutlineColor = config.randomOutlineColor();
		if (randomOutlineColor != newRandomOutlineColor)
		{
			randomBaseColors.clear();
			randomOutlineColors.clear();
			randomOutlineColor = newRandomOutlineColor;
		}

		int newOutlineOpacity = config.outlineOpacity();
		if (outlineOpacity != newOutlineOpacity)
		{
			outlineOpacity = newOutlineOpacity;
			randomOutlineColors.clear();
		}

		outlineColor = applyOpacity(config.outlineColor(), outlineOpacity);
		ghostThrallColor = applyOpacity(config.ghostThrallColor(), outlineOpacity);
		skeletonThrallColor = applyOpacity(config.skeletonThrallColor(), outlineOpacity);
		zombieThrallColor = applyOpacity(config.zombieThrallColor(), outlineOpacity);
	}

	private void rescanThralls()
	{
		WorldView view = client.getTopLevelWorldView();
		if (view == null)
		{
			rescanPending = true;
			return;
		}

		// Compare by identity so survivors keep their colours even if other slots change.
		Set<NPC> present = Collections.newSetFromMap(new IdentityHashMap<>());
		for (NPC npc : view.npcs())
		{
			if (npc != null && THRALL_IDS.contains(npc.getId()))
			{
				present.add(npc);
			}
		}

		if (activeThralls.removeIf(npc -> npc.getWorldView() == view && !present.contains(npc)))
		{
			pruneRandomColors();
		}
		activeThralls.addAll(present);
		rescanPending = false;
	}

	@Provides
	thrallHighlighterConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(thrallHighlighterConfig.class);
	}

	private Color getThrallColor(NPC npc)
	{
		int npcId = npc.getId();

		if (GHOST_THRALL_IDS.contains(npcId))
		{
			return ghostThrallColor;
		}
		else if (SKELETON_THRALL_IDS.contains(npcId))
		{
			return skeletonThrallColor;
		}
		else if (ZOMBIE_THRALL_IDS.contains(npcId))
		{
			return zombieThrallColor;
		}

		return outlineColor;
	}

	private Color getRandomOutlineColor(NPC npc)
	{
		return randomOutlineColors.computeIfAbsent(npc, ignored ->
		{
			Color baseColor = randomBaseColors.computeIfAbsent(npc, key -> generateRandomColor());
			return applyOpacity(baseColor, outlineOpacity);
		});
	}

	private static Color generateRandomColor()
	{
		float hue = ThreadLocalRandom.current().nextFloat();
		return Color.getHSBColor(hue, 0.85f, 1.0f);
	}

	private static Color applyOpacity(Color configuredColor, int opacityPercent)
	{
		int clampedOpacity = Math.max(0, Math.min(100, opacityPercent));
		int pickerAlpha = configuredColor.getAlpha();
		int globalAlpha = Math.round(255 * clampedOpacity / 100.0f);
		int combinedAlpha = Math.round(pickerAlpha * globalAlpha / 255.0f);

		return ColorUtil.colorWithAlpha(configuredColor, combinedAlpha);
	}

	@Override
	public boolean addEntity(Renderable renderable, boolean ui)
	{
		if (renderable instanceof NPC)
		{
			NPC npc = (NPC) renderable;

			if (THRALL_IDS.contains(npc.getId()))
			{
				return !hideThralls;
			}
		}

		return true;
	}
}

/*
 * Copyright (c) 2014-2026 Wurst-Imperium and contributors.
 *
 * This source code is subject to the terms of the GNU General Public
 * License, version 3. If a copy of the GPL was not distributed with this
 * file, You can obtain one at: https://www.gnu.org/licenses/gpl-3.0.txt
 */
package net.wurstclient.hacks;

import java.awt.Color;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.wurstclient.Category;
import net.wurstclient.WurstRenderLayers;
import net.wurstclient.events.RenderListener;
import net.wurstclient.events.UpdateListener;
import net.wurstclient.hack.Hack;
import net.wurstclient.settings.ColorSetting;
import net.wurstclient.settings.SliderSetting;
import net.wurstclient.util.BlockUtils;
import net.wurstclient.util.BufferWithLayer;
import net.wurstclient.util.RegionPos;
import net.wurstclient.util.RenderUtils;

/** Highlights loaded chunks containing several independent player-use clues. */
public final class SuspiciousChunksHack extends Hack
	implements UpdateListener, RenderListener
{
	private final SliderSetting range = new SliderSetting("Range", 64, 16, 128,
		1, SliderSetting.ValueDisplay.INTEGER);
	private final SliderSetting minimumEvidence = new SliderSetting(
		"Minimum evidence", 8, 4, 24, 1,
		SliderSetting.ValueDisplay.INTEGER);
	private final ColorSetting color = new ColorSetting("Color",
		"Chunks with enough player-use evidence are highlighted in this color.",
		new Color(255, 80, 20));
	private final Map<ChunkPos, Set<String>> evidence = new HashMap<>();
	private final Map<ChunkPos, Set<BlockPos>> evidencePositions = new HashMap<>();
	private int scanY;
	private BufferWithLayer buffer;
	private RegionPos bufferRegion;
	private int suspiciousCount;

	public SuspiciousChunksHack()
	{
		super("SuspiciousChunks");
		setCategory(Category.RENDER);
		addSetting(range);
		addSetting(minimumEvidence);
		addSetting(color);
	}

	@Override
	public String getRenderName()
	{
		return getName() + " [" + suspiciousCount + " suspicious chunks]";
	}

	@Override
	protected void onEnable()
	{
		EVENTS.add(UpdateListener.class, this);
		EVENTS.add(RenderListener.class, this);
		if(MC.level != null)
			scanY = MC.level.getMinY();
		resetScan();
	}

	@Override
	protected void onDisable()
	{
		EVENTS.remove(UpdateListener.class, this);
		EVENTS.remove(RenderListener.class, this);
		evidence.clear();
		evidencePositions.clear();
		suspiciousCount = 0;
		closeBuffer();
	}

	private void resetScan()
	{
		evidence.clear();
		evidencePositions.clear();
		suspiciousCount = 0;
		closeBuffer();
	}

	@Override
	public void onUpdate()
	{
		if(MC.player == null || MC.level == null)
			return;
		if(scanY < MC.level.getMinY() || scanY >= MC.level.getMaxY())
			scanY = MC.level.getMinY();
		int r = range.getValueI();
		int baseX = MC.player.blockPosition().getX();
		int baseZ = MC.player.blockPosition().getZ();
		for(int x = -r; x <= r; x++)
			for(int z = -r; z <= r; z++)
			{
				BlockPos pos = new BlockPos(baseX + x, scanY, baseZ + z);
				if(!MC.level.hasChunkAt(pos))
					continue;
				String clue = getClue(MC.level.getBlockState(pos));
				if(clue == null)
					continue;
				ChunkPos chunk = new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);
				evidence.computeIfAbsent(chunk, key -> new HashSet<>()).add(clue);
				evidencePositions.computeIfAbsent(chunk, key -> new HashSet<>()).add(pos);
			}
		scanY++;
		if(scanY >= MC.level.getMaxY())
		{
			buildBuffer();
			evidence.clear();
			evidencePositions.clear();
			scanY = MC.level.getMinY();
		}
	}

	private String getClue(BlockState state)
	{
		String name = BlockUtils.getName(state.getBlock());
		if(name.contains("chest") || name.contains("barrel")
			|| name.contains("shulker_box"))
			return "storage";
		if(name.contains("furnace") || name.equals("minecraft:smoker")
			|| name.equals("minecraft:blast_furnace")
			|| name.equals("minecraft:anvil")
			|| name.equals("minecraft:chipped_anvil")
			|| name.equals("minecraft:damaged_anvil"))
			return "workstation";
		if(name.contains("redstone_wire") || name.contains("repeater")
			|| name.contains("comparator") || name.contains("redstone_torch")
			|| name.endsWith("_button") || name.endsWith("_pressure_plate")
			|| name.equals("minecraft:lever") || name.equals("minecraft:target")
			|| name.equals("minecraft:daylight_detector")
			|| name.equals("minecraft:tripwire_hook")
			|| name.equals("minecraft:tripwire"))
			return "redstone-control";
		if(name.contains("piston") || name.equals("minecraft:observer")
			|| name.equals("minecraft:dispenser")
			|| name.equals("minecraft:dropper")
			|| name.equals("minecraft:hopper")
			|| name.equals("minecraft:crafter"))
			return "automation";
		if(name.equals("minecraft:farmland") || name.equals("minecraft:composter")
			|| name.equals("minecraft:note_block")
			|| name.equals("minecraft:jukebox"))
			return "utility-farm";
		return null;
	}

	private void buildBuffer()
	{
		closeBuffer();
		bufferRegion = RenderUtils.getCameraRegion();
		int threshold = minimumEvidence.getValueI();
		Set<ChunkPos> candidates = new HashSet<>();
		for(Map.Entry<ChunkPos, Set<String>> entry : evidence.entrySet())
		{
			int count = evidencePositions.getOrDefault(entry.getKey(), Set.of()).size();
			Set<String> types = entry.getValue();
			boolean hasStrongClue = types.contains("storage")
				|| types.contains("redstone-control")
				|| types.contains("automation");
			if(count >= threshold && types.size() >= 2 && hasStrongClue)
				candidates.add(entry.getKey());
		}
		suspiciousCount = candidates.size();
		buffer = BufferWithLayer.createAndUpload(WurstRenderLayers.ESP_LINES,
			vc -> buildLines(vc, candidates, bufferRegion));
	}

	private void buildLines(VertexConsumer vc, Set<ChunkPos> chunks,
		RegionPos region)
	{
		int minY = MC.level.getMinY();
		int maxY = MC.level.getMaxY();
		for(ChunkPos chunk : chunks)
		{
			float x1 = chunk.getMinBlockX() - region.x();
			float x2 = x1 + 16;
			float z1 = chunk.getMinBlockZ() - region.z();
			float z2 = z1 + 16;
			for(int y : new int[]{minY, maxY})
			{
				RenderUtils.drawLine(vc, x1, y, z1, x2, y, z1, 0xFFFFFFFF);
				RenderUtils.drawLine(vc, x2, y, z1, x2, y, z2, 0xFFFFFFFF);
				RenderUtils.drawLine(vc, x2, y, z2, x1, y, z2, 0xFFFFFFFF);
				RenderUtils.drawLine(vc, x1, y, z2, x1, y, z1, 0xFFFFFFFF);
			}
			RenderUtils.drawLine(vc, x1, minY, z1, x1, maxY, z1, 0xFFFFFFFF);
			RenderUtils.drawLine(vc, x2, minY, z1, x2, maxY, z1, 0xFFFFFFFF);
			RenderUtils.drawLine(vc, x2, minY, z2, x2, maxY, z2, 0xFFFFFFFF);
			RenderUtils.drawLine(vc, x1, minY, z2, x1, maxY, z2, 0xFFFFFFFF);
		}
	}

	@Override
	public void onRender(PoseStack matrixStack, float partialTicks)
	{
		if(buffer == null)
			return;
		RegionPos region = RenderUtils.getCameraRegion();
		if(!region.equals(bufferRegion))
			buildBuffer();
		matrixStack.pushPose();
		RenderUtils.applyRegionalRenderOffset(matrixStack, bufferRegion);
		buffer.draw(matrixStack, color.getColorF(), 1F);
		matrixStack.popPose();
	}

	private void closeBuffer()
	{
		if(buffer != null)
			buffer.close();
		buffer = null;
		bufferRegion = null;
	}
}

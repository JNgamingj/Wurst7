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

/** Highlights loaded chunks and marks the blocks that caused suspicion. */
public final class SuspiciousChunksHack extends Hack
	implements UpdateListener, RenderListener
{
	private final SliderSetting range = new SliderSetting("Range", 64, 16, 128,
		1, SliderSetting.ValueDisplay.INTEGER);
	private final SliderSetting minimumEvidence = new SliderSetting(
		"Minimum evidence", 8, 4, 24, 1,
		SliderSetting.ValueDisplay.INTEGER);
	private final ColorSetting color = new ColorSetting("Color",
		"Color of chunks with enough player-use evidence.",
		new Color(255, 80, 20));
	private final Map<ChunkPos, Set<String>> evidence = new HashMap<>();
	private final Map<ChunkPos, Set<BlockPos>> evidencePositions = new HashMap<>();
	private final Map<BlockPos, String> clueBlocks = new HashMap<>();
	private Map<ChunkPos, Set<String>> renderEvidence = Map.of();
	private Map<ChunkPos, Set<BlockPos>> renderEvidencePositions = Map.of();
	private Map<BlockPos, String> renderClueBlocks = Map.of();
	private int scanY;
	private BufferWithLayer buffer;
	private BufferWithLayer locatorBuffer;
	private RegionPos bufferRegion;
	private int suspiciousCount;
	private int storageCount;
	private int workstationCount;
	private int redstoneCount;
	private int automationCount;
	private int utilityCount;
	private int lowestEvidenceY;
	private int highestEvidenceY;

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
		return getName() + " [" + suspiciousCount + " chunks | S:"
			+ storageCount + " W:" + workstationCount + " R:" + redstoneCount
			+ " A:" + automationCount + " F:" + utilityCount
			+ (suspiciousCount > 0 ? " | Y:" + lowestEvidenceY + "-"
				+ highestEvidenceY : "") + "]";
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
		clueBlocks.clear();
		renderEvidence = Map.of();
		renderEvidencePositions = Map.of();
		renderClueBlocks = Map.of();
		suspiciousCount = 0;
		lowestEvidenceY = 0;
		highestEvidenceY = 0;
		closeBuffer();
	}

	private void resetScan()
	{
		evidence.clear();
		evidencePositions.clear();
		clueBlocks.clear();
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
				clueBlocks.put(pos.immutable(), clue);
			}
		scanY++;
		if(scanY >= MC.level.getMaxY())
		{
			renderEvidence = copySetMap(evidence);
			renderEvidencePositions = copySetMap(evidencePositions);
			renderClueBlocks = Map.copyOf(clueBlocks);
			buildBuffer();
			evidence.clear();
			evidencePositions.clear();
			clueBlocks.clear();
			scanY = MC.level.getMinY();
		}
	}

	private String getClue(BlockState state)
	{
		String name = BlockUtils.getName(state.getBlock());
		if(name.contains("chest") || name.contains("barrel")
			|| name.contains("shulker_box") || name.equals("minecraft:ender_chest"))
			return "storage";
		if(name.contains("furnace") || name.equals("minecraft:smoker")
			|| name.equals("minecraft:blast_furnace")
			|| name.contains("anvil"))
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

	private <K, V> Map<K, Set<V>> copySetMap(Map<K, Set<V>> source)
	{
		Map<K, Set<V>> copy = new HashMap<>();
		source.forEach((key, values) -> copy.put(key, Set.copyOf(values)));
		return Map.copyOf(copy);
	}

	private void buildBuffer()
	{
		closeBuffer();
		bufferRegion = RenderUtils.getCameraRegion();
		int threshold = minimumEvidence.getValueI();
		Set<ChunkPos> candidates = new HashSet<>();
		for(Map.Entry<ChunkPos, Set<String>> entry : renderEvidence.entrySet())
		{
			int count = renderEvidencePositions.getOrDefault(entry.getKey(), Set.of()).size();
			Set<String> types = entry.getValue();
			boolean hasStrongClue = types.contains("storage")
				|| types.contains("redstone-control")
				|| types.contains("automation");
			if(count >= threshold && types.size() >= 2 && hasStrongClue)
				candidates.add(entry.getKey());
		}
		suspiciousCount = candidates.size();
		storageCount = 0;
		workstationCount = 0;
		redstoneCount = 0;
		automationCount = 0;
		utilityCount = 0;
		for(ChunkPos chunk : candidates)
		{
			Set<String> types = renderEvidence.getOrDefault(chunk, Set.of());
			if(types.contains("storage"))
				storageCount++;
			if(types.contains("workstation"))
				workstationCount++;
			if(types.contains("redstone-control"))
				redstoneCount++;
			if(types.contains("automation"))
				automationCount++;
			if(types.contains("utility-farm"))
				utilityCount++;
		}
		lowestEvidenceY = Integer.MAX_VALUE;
		highestEvidenceY = Integer.MIN_VALUE;
		for(ChunkPos chunk : candidates)
			for(BlockPos pos : renderEvidencePositions.getOrDefault(chunk, Set.of()))
			{
				lowestEvidenceY = Math.min(lowestEvidenceY, pos.getY());
				highestEvidenceY = Math.max(highestEvidenceY, pos.getY());
			}
		if(candidates.isEmpty())
		{
			lowestEvidenceY = 0;
			highestEvidenceY = 0;
		}
		buffer = BufferWithLayer.createAndUpload(WurstRenderLayers.ESP_LINES,
			vc -> buildLines(vc, candidates, bufferRegion));
		// A separate full-height cyan cage keeps the suspicious chunk visible
		// from the surface, while the existing white box stays tight around
		// the actual evidence Y-levels.
		locatorBuffer = BufferWithLayer.createAndUpload(
			WurstRenderLayers.ESP_LINES,
			vc -> buildLocatorLines(vc, candidates, bufferRegion));
	}

	private void buildLocatorLines(VertexConsumer vc, Set<ChunkPos> chunks,
		RegionPos region)
	{
		float minY = MC.level.getMinY();
		float maxY = MC.level.getMaxY();
		for(ChunkPos chunk : chunks)
		{
			float x1 = chunk.getMinBlockX() - region.x();
			float x2 = x1 + 16;
			float z1 = chunk.getMinBlockZ() - region.z();
			float z2 = z1 + 16;
			// Full-height locator cage: cyan vertical edges plus a top frame.
			RenderUtils.drawLine(vc, x1, minY, z1, x1, maxY, z1, 0xFF40DFFF);
			RenderUtils.drawLine(vc, x2, minY, z1, x2, maxY, z1, 0xFF40DFFF);
			RenderUtils.drawLine(vc, x2, minY, z2, x2, maxY, z2, 0xFF40DFFF);
			RenderUtils.drawLine(vc, x1, minY, z2, x1, maxY, z2, 0xFF40DFFF);
			RenderUtils.drawLine(vc, x1, maxY, z1, x2, maxY, z1, 0xFF40DFFF);
			RenderUtils.drawLine(vc, x2, maxY, z1, x2, maxY, z2, 0xFF40DFFF);
			RenderUtils.drawLine(vc, x2, maxY, z2, x1, maxY, z2, 0xFF40DFFF);
			RenderUtils.drawLine(vc, x1, maxY, z2, x1, maxY, z1, 0xFF40DFFF);
		}
	}

	private void buildLines(VertexConsumer vc, Set<ChunkPos> chunks,
		RegionPos region)
	{
		int minY = MC.level.getMinY();
		int maxY = MC.level.getMaxY();
		for(ChunkPos chunk : chunks)
		{
			Set<BlockPos> positions =
				renderEvidencePositions.getOrDefault(chunk, Set.of());
			int clueMinY = positions.stream().mapToInt(BlockPos::getY)
				.min().orElse(MC.player.blockPosition().getY());
			int clueMaxY = positions.stream().mapToInt(BlockPos::getY)
				.max().orElse(clueMinY);
			// Tight vertical bounds show the actual evidence band, not the
			// entire world height (which can span more than 300 blocks).
			int y1 = Math.max(minY, clueMinY - 3);
			int y2 = Math.min(maxY, clueMaxY + 4);
			float x1 = chunk.getMinBlockX() - region.x();
			float x2 = x1 + 16;
			float z1 = chunk.getMinBlockZ() - region.z();
			float z2 = z1 + 16;
			for(int y : new int[]{y1, y2})
			{
				RenderUtils.drawLine(vc, x1, y, z1, x2, y, z1, 0xFFFFFFFF);
				RenderUtils.drawLine(vc, x2, y, z1, x2, y, z2, 0xFFFFFFFF);
				RenderUtils.drawLine(vc, x2, y, z2, x1, y, z2, 0xFFFFFFFF);
				RenderUtils.drawLine(vc, x1, y, z2, x1, y, z1, 0xFFFFFFFF);
			}
			RenderUtils.drawLine(vc, x1, y1, z1, x1, y2, z1, 0xFFFFFFFF);
			RenderUtils.drawLine(vc, x2, y1, z1, x2, y2, z1, 0xFFFFFFFF);
			RenderUtils.drawLine(vc, x2, y1, z2, x2, y2, z2, 0xFFFFFFFF);
			RenderUtils.drawLine(vc, x1, y1, z2, x1, y2, z2, 0xFFFFFFFF);
		}

		for(Map.Entry<BlockPos, String> entry : renderClueBlocks.entrySet())
		{
			BlockPos pos = entry.getKey();
			ChunkPos chunk = new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);
			if(!chunks.contains(chunk))
				continue;
			float x = pos.getX() - region.x();
			float y = pos.getY();
			float z = pos.getZ() - region.z();
			float x2 = x + 1;
			float y2 = y + 1;
			float z2 = z + 1;
			int markerColor = getClueColor(entry.getValue());
			drawBlockOutline(vc, x, y, z, x2, y2, z2, markerColor);
		}
	}

	private int getClueColor(String clue)
	{
		return switch(clue)
		{
			case "storage" -> 0xFFFF4040;
			case "workstation" -> 0xFFFFA020;
			case "redstone-control" -> 0xFFFFFF40;
			case "automation" -> 0xFFB060FF;
			case "utility-farm" -> 0xFF40E080;
			default -> 0xFFFFFFFF;
		};
	}

	private void drawBlockOutline(VertexConsumer vc, float x1, float y1,
		float z1, float x2, float y2, float z2, int c)
	{
		RenderUtils.drawLine(vc, x1, y1, z1, x2, y1, z1, c);
		RenderUtils.drawLine(vc, x2, y1, z1, x2, y1, z2, c);
		RenderUtils.drawLine(vc, x2, y1, z2, x1, y1, z2, c);
		RenderUtils.drawLine(vc, x1, y1, z2, x1, y1, z1, c);
		RenderUtils.drawLine(vc, x1, y2, z1, x2, y2, z1, c);
		RenderUtils.drawLine(vc, x2, y2, z1, x2, y2, z2, c);
		RenderUtils.drawLine(vc, x2, y2, z2, x1, y2, z2, c);
		RenderUtils.drawLine(vc, x1, y2, z2, x1, y2, z1, c);
		RenderUtils.drawLine(vc, x1, y1, z1, x1, y2, z1, c);
		RenderUtils.drawLine(vc, x2, y1, z1, x2, y2, z1, c);
		RenderUtils.drawLine(vc, x2, y1, z2, x2, y2, z2, c);
		RenderUtils.drawLine(vc, x1, y1, z2, x1, y2, z2, c);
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
		if(locatorBuffer != null)
			locatorBuffer.draw(matrixStack, 0xFF40DFFF);
		matrixStack.popPose();
	}

	private void closeBuffer()
	{
		if(buffer != null)
			buffer.close();
		if(locatorBuffer != null)
			locatorBuffer.close();
		buffer = null;
		locatorBuffer = null;
		bufferRegion = null;
	}
}
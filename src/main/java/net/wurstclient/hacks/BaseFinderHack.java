/*
 * Copyright (c) 2014-2026 Wurst-Imperium and contributors.
 *
 * This source code is subject to the terms of the GNU General Public
 * License, version 3. If a copy of the GPL was not distributed with this
 * file, You can obtain one at: https://www.gnu.org/licenses/gpl-3.0.txt
 */
package net.wurstclient.hacks;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.core.BlockPos;
import net.wurstclient.Category;
import net.wurstclient.SearchTags;
import net.wurstclient.WurstRenderLayers;
import net.wurstclient.events.RenderListener;
import net.wurstclient.events.UpdateListener;
import net.wurstclient.hack.Hack;
import net.wurstclient.settings.BlockListSetting;
import net.wurstclient.settings.ColorSetting;
import net.wurstclient.settings.SliderSetting;
import net.wurstclient.util.BlockUtils;
import net.wurstclient.util.BlockVertexCompiler;
import net.wurstclient.util.ChatUtils;
import net.wurstclient.util.EasyVertexBuffer;
import net.wurstclient.util.RegionPos;
import net.wurstclient.util.RenderUtils;

@SearchTags({"base finder", "factions"})
public final class BaseFinderHack extends Hack
	implements UpdateListener, RenderListener
{
	private final BlockListSetting naturalBlocks = new BlockListSetting(
		"Natural Blocks",
		"These blocks will be considered part of natural generation.\n\n"
			+ "They will NOT be highlighted as player bases.",
		"minecraft:acacia_leaves", "minecraft:acacia_log", "minecraft:air",
		"minecraft:azalea", "minecraft:azalea_leaves", "minecraft:big_dripleaf",
		"minecraft:big_dripleaf_stem",
		"minecraft:allium", "minecraft:amethyst_block",
		"minecraft:amethyst_cluster", "minecraft:andesite",
		"minecraft:azure_bluet", "minecraft:bedrock", "minecraft:birch_leaves",
		"minecraft:birch_log", "minecraft:blue_orchid",
		"minecraft:brown_mushroom", "minecraft:brown_mushroom_block",
		"minecraft:bubble_column", "minecraft:budding_amethyst",
		"minecraft:calcite", "minecraft:cave_air", "minecraft:cave_vines",
		"minecraft:cave_vines_plant", "minecraft:clay",
		"minecraft:coal_ore", "minecraft:cobweb", "minecraft:copper_ore",
		"minecraft:cornflower", "minecraft:dandelion",
		"minecraft:dark_oak_leaves", "minecraft:dark_oak_log",
		"minecraft:dead_bush", "minecraft:deepslate",
		"minecraft:deepslate_coal_ore", "minecraft:deepslate_copper_ore",
		"minecraft:deepslate_diamond_ore", "minecraft:deepslate_emerald_ore",
		"minecraft:deepslate_gold_ore", "minecraft:deepslate_iron_ore",
		"minecraft:deepslate_lapis_ore", "minecraft:deepslate_redstone_ore",
		"minecraft:diamond_ore", "minecraft:diorite", "minecraft:dirt",
		"minecraft:dripstone_block", "minecraft:emerald_ore", "minecraft:fern",
		"minecraft:glow_lichen", "minecraft:gold_ore", "minecraft:granite",
		"minecraft:grass", "minecraft:grass_block", "minecraft:gravel",
		"minecraft:ice", "minecraft:packed_ice", "minecraft:blue_ice", "minecraft:frosted_ice", "minecraft:infested_stone", "minecraft:iron_ore", "minecraft:flowering_azalea",
		"minecraft:flowering_azalea_leaves",
		"minecraft:jungle_leaves", "minecraft:jungle_log", "minecraft:kelp",
		"minecraft:kelp_plant", "minecraft:lapis_ore",
		"minecraft:large_amethyst_bud", "minecraft:large_fern",
		"minecraft:lava", "minecraft:lilac", "minecraft:lily_of_the_valley",
		"minecraft:lily_pad", "minecraft:medium_amethyst_bud",
		"minecraft:moss_block", "minecraft:moss_carpet",
		"minecraft:mossy_cobblestone", "minecraft:mushroom_stem",
		"minecraft:nether_quartz_ore", "minecraft:netherrack",
		"minecraft:oak_leaves", "minecraft:oak_log", "minecraft:obsidian",
		"minecraft:orange_tulip", "minecraft:oxeye_daisy", "minecraft:peony",
		"minecraft:pink_tulip", "minecraft:pointed_dripstone",
		"minecraft:poppy", "minecraft:red_mushroom",
		"minecraft:red_mushroom_block", "minecraft:red_tulip",
		"minecraft:redstone_ore", "minecraft:rose_bush", "minecraft:sand",
		"minecraft:sandstone", "minecraft:seagrass",
		"minecraft:small_amethyst_bud", "minecraft:small_dripleaf",
		"minecraft:smooth_basalt", "minecraft:spore_blossom",
		"minecraft:snow", "minecraft:spawner", "minecraft:spruce_leaves",
		"minecraft:spruce_log", "minecraft:stone", "minecraft:sunflower",
		"minecraft:tall_grass", "minecraft:tall_seagrass", "minecraft:tuff",
		"minecraft:rooted_dirt", "minecraft:hanging_roots",
		"minecraft:vine", "minecraft:water", "minecraft:white_tulip",
		"minecraft:bamboo", "minecraft:bamboo_sapling", "minecraft:bamboo_stalk",
		"minecraft:snow_block", "minecraft:snow_layer", "minecraft:powder_snow",
		"minecraft:terracotta", "minecraft:white_terracotta",
		"minecraft:orange_terracotta", "minecraft:magenta_terracotta",
		"minecraft:light_blue_terracotta", "minecraft:yellow_terracotta",
		"minecraft:lime_terracotta", "minecraft:pink_terracotta",
		"minecraft:gray_terracotta", "minecraft:light_gray_terracotta",
		"minecraft:cyan_terracotta", "minecraft:purple_terracotta",
		"minecraft:blue_terracotta", "minecraft:brown_terracotta",
		"minecraft:green_terracotta", "minecraft:red_terracotta",
		"minecraft:black_terracotta",
		"minecraft:basalt", "minecraft:polished_basalt",
		"minecraft:blackstone", "minecraft:polished_blackstone",
		"minecraft:polished_blackstone_bricks", "minecraft:cracked_polished_blackstone_bricks",
		"minecraft:gilded_blackstone", "minecraft:netherrack",
		"minecraft:nether_gold_ore", "minecraft:nether_quartz_ore",
		"minecraft:ancient_debris", "minecraft:magma_block",
		"minecraft:soul_sand", "minecraft:soul_soil",
		"minecraft:crimson_nylium", "minecraft:warped_nylium",
		"minecraft:crimson_stem", "minecraft:warped_stem",
		"minecraft:stripped_crimson_stem", "minecraft:stripped_warped_stem",
		"minecraft:crimson_hyphae", "minecraft:warped_hyphae",
		"minecraft:stripped_crimson_hyphae", "minecraft:stripped_warped_hyphae",
		"minecraft:crimson_roots", "minecraft:warped_roots",
		"minecraft:nether_sprouts", "minecraft:weeping_vines",
		"minecraft:weeping_vines_plant", "minecraft:twisting_vines",
		"minecraft:twisting_vines_plant", "minecraft:shroomlight",
		"minecraft:crimson_fungus", "minecraft:warped_fungus",
		"minecraft:nether_wart_block", "minecraft:warped_wart_block",
		"minecraft:glowstone", "minecraft:fire", "minecraft:soul_fire",
		"minecraft:end_stone", "minecraft:end_stone_bricks",
		"minecraft:chorus_plant", "minecraft:chorus_flower",
		"minecraft:purpur_block", "minecraft:purpur_pillar",
		"minecraft:end_rod", "minecraft:obsidian",
		"minecraft:packed_mud", "minecraft:mud", "minecraft:muddy_mangrove_roots",
		"minecraft:mangrove_roots", "minecraft:mangrove_leaves",
		"minecraft:mangrove_log", "minecraft:mangrove_propagule",
		"minecraft:cherry_log", "minecraft:cherry_leaves",
		"minecraft:stripped_cherry_log", "minecraft:cherry_sapling",
		"minecraft:pink_petals", "minecraft:leaf_litter",
		"minecraft:pale_moss_block", "minecraft:pale_moss_carpet",
		"minecraft:pale_hanging_moss", "minecraft:pale_oak_log",
		"minecraft:pale_oak_leaves", "minecraft:pale_oak_sapling",
		"minecraft:resin_block", "minecraft:resin_bricks",
		"minecraft:ochre_froglight", "minecraft:verdant_froglight",
		"minecraft:pearlescent_froglight");
	
	private final ColorSetting color = new ColorSetting("Color",
		"Man-made blocks will be highlighted in this color.", Color.RED);
	private final ColorSetting storageColor = new ColorSetting("Storage Color",
		"Containers and interactive blocks will be highlighted in this color.",
		Color.ORANGE);
	private final ColorSetting roomColor = new ColorSetting("Room Color",
		"Room-like structures will be highlighted in this color.", Color.CYAN);
	private final SliderSetting range = new SliderSetting("Range",
		"Horizontal scan radius in blocks. The scan covers the full world height. Larger ranges take longer and use more CPU.",
		64, 16, 128, 1, SliderSetting.ValueDisplay.INTEGER);
	
	private ArrayList<String> blockNames;
	
	private final HashSet<BlockPos> matchingBlocks = new HashSet<>();
	private final HashSet<BlockPos> storageBlocks = new HashSet<>();
	private HashSet<BlockPos> roomLikeBlocks = new HashSet<>();
	private ArrayList<int[]> vertices = new ArrayList<>();
	private ArrayList<int[]> storageVertices = new ArrayList<>();
	private ArrayList<int[]> roomVertices = new ArrayList<>();
	private EasyVertexBuffer vertexBuffer;
	private EasyVertexBuffer storageBuffer;
	private EasyVertexBuffer roomBuffer;
	
	private int messageTimer = 0;
	private int counter;
	private int roomCount;
	private int scanY;
	private int scanMinY;
	private int scanMaxY;
	private int scanCenterX;
	private int scanCenterZ;
	private int previewLayerCounter;
	private int scanIndex;
	private boolean scanInitialized;
	
	private RegionPos lastRegion;
	
	public BaseFinderHack()
	{
		super("BaseFinder");
		setCategory(Category.RENDER);
		addSetting(naturalBlocks);
		addSetting(color);
		addSetting(storageColor);
		addSetting(roomColor);
		addSetting(range);
	}
	
	@Override
	public String getRenderName()
	{
		String name = getName() + " [";
		
		// counter
		if(counter == 1)
			name += "1 block";
		else if(counter == 0)
			name += "nothing";
		else
			name += counter + " blocks";
		
		name += " found, " + storageBlocks.size() + " storage, " + roomCount + " rooms]";
		return name;
	}
	
	@Override
	protected void onEnable()
	{
		// reset timer
		messageTimer = 0;
		roomCount = 0;
		scanInitialized = false;
		previewLayerCounter = 0;
		blockNames = new ArrayList<>(naturalBlocks.getBlockNames());
		Collections.sort(blockNames);
		
		EVENTS.add(UpdateListener.class, this);
		EVENTS.add(RenderListener.class, this);
	}
	
	@Override
	protected void onDisable()
	{
		EVENTS.remove(UpdateListener.class, this);
		EVENTS.remove(RenderListener.class, this);
		matchingBlocks.clear();
		storageBlocks.clear();
		roomLikeBlocks.clear();
		vertices.clear();
		storageVertices.clear();
		roomVertices.clear();
		
		if(vertexBuffer != null)
			vertexBuffer.close();
		if(storageBuffer != null)
			storageBuffer.close();
		if(roomBuffer != null)
			roomBuffer.close();
		vertexBuffer = null;
		storageBuffer = null;
		roomBuffer = null;
		lastRegion = null;
	}
	
	@Override
	public void onRender(PoseStack matrixStack, float partialTicks)
	{
		RegionPos region = RenderUtils.getCameraRegion();
		if(!region.equals(lastRegion))
			uploadBuffers(region);
		
		if(vertexBuffer == null)
			return;
		
		matrixStack.pushPose();
		RenderUtils.applyRegionalRenderOffset(matrixStack, region);
		
		vertexBuffer.draw(matrixStack, WurstRenderLayers.ESP_QUADS,
			color.getColorF(), 0.07F);
		if(storageBuffer != null)
			storageBuffer.draw(matrixStack, WurstRenderLayers.ESP_QUADS,
				storageColor.getColorF(), 0.18F);
		if(roomBuffer != null)
			roomBuffer.draw(matrixStack, WurstRenderLayers.ESP_QUADS,
				roomColor.getColorF(), 0.10F);
		
		matrixStack.popPose();
	}
	
	@Override
	public void onUpdate()
	{
		if(MC.player == null || MC.level == null)
			return;
		
		// Scan a useful vertical window around the player instead of waiting
		// for every layer in the entire world. The scan center stays fixed for
		// one pass, so walking does not keep moving the goalposts.
		if(!scanInitialized)
			startScanPass();
		
		int r = range.getValueI();
		int diameter = r * 2 + 1;
		int layerSize = diameter * diameter;
		long deadline = System.nanoTime() + 1_500_000L;
		int processed = 0;
		
		// Limit work per tick by both time and block count. This keeps scanning
		// from monopolizing the client thread and causing frame-time spikes.
		while(scanY < scanMaxY && processed < 2048
			&& System.nanoTime() < deadline)
		{
			int x = scanIndex / diameter - r;
			int z = scanIndex % diameter - r;
			BlockPos pos = new BlockPos(scanCenterX + x, scanY,
				scanCenterZ + z);
			if(MC.level.hasChunkAt(pos)
				&& Collections.binarySearch(blockNames, BlockUtils.getName(pos)) < 0)
			{
				matchingBlocks.add(pos);
				if(BlockUtils.isInteractive(MC.level.getBlockState(pos)))
					storageBlocks.add(pos);
			}
			
			scanIndex++;
			processed++;
			if(scanIndex >= layerSize)
			{
				scanIndex = 0;
				scanY++;
				previewLayerCounter++;
			}
		}
		
		counter = matchingBlocks.size();
		
		// Refresh partial highlights only after a substantial amount of work;
		// buffer compilation itself can be expensive on large result sets.
		if(previewLayerCounter >= 32 && scanY < scanMaxY)
		{
			previewLayerCounter = 0;
			vertices = BlockVertexCompiler.compile(matchingBlocks);
			storageVertices = BlockVertexCompiler.compile(storageBlocks);
			uploadBuffers(RenderUtils.getCameraRegion());
		}
		
		if(scanY < scanMaxY)
			return;
		
		// Finish the pass with room detection and a final buffer refresh.
		roomLikeBlocks = findRoomLikeBlocks();
		vertices = BlockVertexCompiler.compile(matchingBlocks);
		storageVertices = BlockVertexCompiler.compile(storageBlocks);
		roomVertices = BlockVertexCompiler.compile(roomLikeBlocks);
		RegionPos region = RenderUtils.getCameraRegion();
		uploadBuffers(region);
		matchingBlocks.clear();
		storageBlocks.clear();
		startScanPass();
	}
	
	private void startScanPass()
	{
		int playerY = MC.player.blockPosition().getY();
		scanCenterX = MC.player.blockPosition().getX();
		scanCenterZ = MC.player.blockPosition().getZ();
		scanMinY = Math.max(MC.level.getMinY(), playerY - 96);
		scanMaxY = Math.min(MC.level.getMaxY(), playerY + 33);
		scanY = scanMinY;
		scanIndex = 0;
		previewLayerCounter = 0;
		scanInitialized = true;
	}

	private void uploadBuffers(RegionPos region)
	{
		if(vertexBuffer != null)
			vertexBuffer.close();
		if(storageBuffer != null)
			storageBuffer.close();
		if(roomBuffer != null)
			roomBuffer.close();
		vertexBuffer = createBuffer(vertices, region);
		storageBuffer = createBuffer(storageVertices, region);
		roomBuffer = createBuffer(roomVertices, region);
		lastRegion = region;
	}

	private EasyVertexBuffer createBuffer(ArrayList<int[]> data, RegionPos region)
	{
		return EasyVertexBuffer.createAndUpload(PrimitiveTopology.QUADS,
			DefaultVertexFormat.POSITION_COLOR, buffer -> {
				for(int[] vertex : data)
					buffer.addVertex(vertex[0] - region.x(), vertex[1],
						vertex[2] - region.z()).setColor(0xFFFFFFFF);
			});
	}

	private HashSet<BlockPos> findRoomLikeBlocks()
	{
		HashSet<BlockPos> remaining = new HashSet<>(matchingBlocks);
		HashSet<BlockPos> result = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		roomCount = 0;
		
		while(!remaining.isEmpty())
		{
			BlockPos start = remaining.iterator().next();
			remaining.remove(start);
			queue.add(start);
			ArrayList<BlockPos> component = new ArrayList<>();
			int minX = start.getX(), maxX = minX;
			int minY = start.getY(), maxY = minY;
			int minZ = start.getZ(), maxZ = minZ;
			
			while(!queue.isEmpty())
			{
				BlockPos pos = queue.removeFirst();
				component.add(pos);
				minX = Math.min(minX, pos.getX());
				maxX = Math.max(maxX, pos.getX());
				minY = Math.min(minY, pos.getY());
				maxY = Math.max(maxY, pos.getY());
				minZ = Math.min(minZ, pos.getZ());
				maxZ = Math.max(maxZ, pos.getZ());
				for(int[] dir : DIRECTIONS)
				{
					BlockPos neighbor = pos.offset(dir[0], dir[1], dir[2]);
					if(remaining.remove(neighbor))
						queue.addLast(neighbor);
				}
			}
			
			int width = maxX - minX + 1;
			int height = maxY - minY + 1;
			int depth = maxZ - minZ + 1;
			// Dense connected masses are usually terrain (mountains, cliffs, caves),
			// not room walls. Keep sparse, bounded structures as room candidates.
			double boxVolume = (double)width * height * depth;
			double fillRatio = component.size() / boxVolume;
			boolean hasNearbyStorage = false;
			for(BlockPos storage : storageBlocks)
				if(storage.getX() >= minX - 8 && storage.getX() <= maxX + 8
					&& storage.getZ() >= minZ - 8 && storage.getZ() <= maxZ + 8
					&& storage.getY() >= minY - 8 && storage.getY() <= maxY + 8)
				{
					hasNearbyStorage = true;
					break;
				}
			if(component.size() >= 20 && width >= 4 && depth >= 4
				&& height >= 3 && height <= 16
				&& width <= 48 && depth <= 48
				&& fillRatio < 0.55 && hasNearbyStorage)
			{
				roomCount++;
				result.addAll(component);
			}
		}
		return result;
	}

	private static final int[][] DIRECTIONS = {
		{1, 0, 0}, {-1, 0, 0}, {0, 1, 0},
		{0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
}

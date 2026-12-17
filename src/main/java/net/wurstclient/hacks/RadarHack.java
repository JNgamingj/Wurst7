/*
 * Copyright (c) 2014-2026 Wurst-Imperium and contributors.
 *
 * This source code is subject to the terms of the GNU General Public
 * License, version 3. If a copy of the GPL was not distributed with this
 * file, You can obtain one at: https://www.gnu.org/licenses/gpl-3.0.txt
 */
package net.wurstclient.hacks;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Avatar;
import net.wurstclient.Category;
import net.wurstclient.SearchTags;
import net.wurstclient.clickgui.Window;
import net.wurstclient.clickgui.components.RadarComponent;
import net.wurstclient.events.UpdateListener;
import net.wurstclient.hack.Hack;
import net.wurstclient.settings.CheckboxSetting;
import net.wurstclient.settings.SliderSetting;
import net.wurstclient.settings.SliderSetting.ValueDisplay;
import net.wurstclient.settings.filterlists.EntityFilterList;
import net.wurstclient.settings.filters.*;
import net.wurstclient.util.EntityUtils;

@SearchTags({"MiniMap", "mini map", "player locator", "last seen players"})
public final class RadarHack extends Hack implements UpdateListener
{
	private static final long TRACK_RETENTION_MS = 10 * 60 * 1000L;
	private static final int MAX_TRACKED_PLAYERS = 512;

	private final Window window;
	private final ArrayList<Entity> entities = new ArrayList<>();
	private final Map<String, PlayerTrack> playerTracks = new LinkedHashMap<>();

	private Avatar nearestPlayer;
	private PlayerTrack nearestPlayerTrack;

	private final SliderSetting radius = new SliderSetting("Map range",
		"Map scale in blocks. Players beyond this range are shown at the edge.",
		1024, 64, 4096, 64, ValueDisplay.INTEGER);

	private final CheckboxSetting showRadar =
		new CheckboxSetting("Show Radar", true);

	private final SliderSetting alertRadius = new SliderSetting("Popup radius",
		"Show the radar only while a live player is within this distance.",
		512, 64, 4096, 64, ValueDisplay.INTEGER);

	private final CheckboxSetting rotate =
		new CheckboxSetting("Rotate with player", true);

	private final EntityFilterList entityFilters =
		new EntityFilterList(FilterPlayersSetting.genericVision(false),
			FilterCreativeSetting.genericVision(false),
			FilterSleepingSetting.genericVision(false),
			FilterHostileSetting.genericVision(false),
			FilterNeutralSetting.genericVision(
				AttackDetectingEntityFilter.Mode.OFF),
			FilterPassiveSetting.genericVision(false),
			FilterPassiveWaterSetting.genericVision(false),
			FilterBatsSetting.genericVision(true),
			FilterSlimesSetting.genericVision(false),
			FilterInvisibleSetting.genericVision(false),
			FilterInteractionsSetting.genericVision(false));

	public RadarHack()
	{
		super("Radar");
		setCategory(Category.RENDER);
		addSetting(radius);
		addSetting(showRadar);
		addSetting(alertRadius);
		addSetting(rotate);
		entityFilters.forEach(this::addSetting);

		window = new Window("Player Radar");
		window.setPinned(true);
		window.setInvisible(true);
		window.add(new RadarComponent(this));
	}

	@Override
	public String getRenderName()
	{
		if(nearestPlayerTrack == null)
			return getName() + " [no players tracked]";

		long distance = Math.round(getDistanceTo(nearestPlayerTrack));
		return getName() + " [nearest known: " + nearestPlayerTrack.name
			+ " - " + distance + " blocks]";
	}

	@Override
	protected void onEnable()
	{
		EVENTS.add(UpdateListener.class, this);
		window.setInvisible(true);
	}

	@Override
	protected void onDisable()
	{
		EVENTS.remove(UpdateListener.class, this);
		window.setInvisible(true);
		entities.clear();
		playerTracks.clear();
		nearestPlayer = null;
		nearestPlayerTrack = null;
	}

	@Override
	public void onUpdate()
	{
		entities.clear();
		if(MC.player == null)
		{
			window.setInvisible(true);
			nearestPlayer = null;
			nearestPlayerTrack = null;
			return;
		}

		long now = System.currentTimeMillis();
		Stream<Avatar> stream =
			EntityUtils.getAliveEntities(Avatar.class)
				.filter(EntityUtils.IS_NOT_SELF);
		stream = entityFilters.applyTo(stream);

		List<Avatar> visiblePlayers = stream.collect(Collectors.toList());
		entities.addAll(visiblePlayers);

		double nearestLiveDistance = visiblePlayers.stream()
			.mapToDouble(player -> MC.player.distanceTo(player))
			.min().orElse(Double.POSITIVE_INFINITY);
		window.setInvisible(!showRadar.isChecked()
			|| nearestLiveDistance > alertRadius.getValue());

		for(Avatar player : visiblePlayers)
		{
			String name = player.getName().getString();
			playerTracks.put(name, new PlayerTrack(name, player, player.getX(),
				player.getY(), player.getZ(), now));
		}

		playerTracks.values().removeIf(
			track -> now - track.lastSeen > TRACK_RETENTION_MS);

		while(playerTracks.size() > MAX_TRACKED_PLAYERS)
		{
			String oldestName = playerTracks.values().stream()
				.min(Comparator.comparingLong(track -> track.lastSeen))
				.map(track -> track.name).orElse(null);
			if(oldestName == null)
				break;
			playerTracks.remove(oldestName);
		}

		nearestPlayerTrack = playerTracks.values().stream()
			.min(Comparator.comparingDouble(this::getDistanceTo))
			.orElse(null);
		nearestPlayer = nearestPlayerTrack == null ? null
			: nearestPlayerTrack.entity;

		if(nearestPlayerTrack == null)
			window.setTitle("Player Radar | no players tracked");
		else
			window.setTitle("Player Radar | nearest "
				+ Math.round(getDistanceTo(nearestPlayerTrack)) + " blocks");
	}

	private double getDistanceTo(PlayerTrack track)
	{
		double dx = MC.player.getX() - track.x;
		double dy = MC.player.getY() - track.y;
		double dz = MC.player.getZ() - track.z;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	public Avatar getNearestPlayer()
	{
		return nearestPlayer;
	}

	public PlayerTrack getNearestPlayerTrack()
	{
		return nearestPlayerTrack;
	}

	public Window getWindow()
	{
		return window;
	}

	public Iterable<Entity> getEntities()
	{
		return Collections.unmodifiableList(entities);
	}

	public Collection<PlayerTrack> getPlayerTracks()
	{
		return new ArrayList<>(playerTracks.values());
	}

	public double getRadius()
	{
		return radius.getValue();
	}

	public double getAlertRadius()
	{
		return alertRadius.getValue();
	}

	public boolean isRotateEnabled()
	{
		return rotate.isChecked();
	}

	public static final class PlayerTrack
	{
		private final String name;
		private final Avatar entity;
		private final double x;
		private final double y;
		private final double z;
		private final long lastSeen;

		private PlayerTrack(String name, Avatar entity, double x, double y,
			double z, long lastSeen)
		{
			this.name = name;
			this.entity = entity;
			this.x = x;
			this.y = y;
			this.z = z;
			this.lastSeen = lastSeen;
		}

		public String getName()
		{
			return name;
		}

		public double getX()
		{
			return x;
		}

		public double getZ()
		{
			return z;
		}

		public long getLastSeen()
		{
			return lastSeen;
		}
	}
}
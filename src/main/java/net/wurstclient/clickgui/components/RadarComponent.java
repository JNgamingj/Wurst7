/*
 * Copyright (c) 2014-2026 Wurst-Imperium and contributors.
 *
 * This source code is subject to the terms of the GNU General Public
 * License, version 3. If a copy of the GPL was not distributed with this
 * file, You can obtain one at: https://www.gnu.org/licenses/gpl-3.0.txt
 */
package net.wurstclient.clickgui.components;

import org.joml.Matrix3x2fStack;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.wurstclient.clickgui.ClickGui;
import net.wurstclient.clickgui.ClickGuiIcons;
import net.wurstclient.clickgui.Component;
import net.wurstclient.hacks.RadarHack;
import net.wurstclient.hacks.RadarHack.PlayerTrack;
import net.wurstclient.util.RenderUtils;

public final class RadarComponent extends Component
{
	private final RadarHack hack;

	public RadarComponent(RadarHack hack)
	{
		this.hack = hack;
		setWidth(getDefaultWidth());
		setHeight(getDefaultHeight());
	}

	@Override
	public void render(GuiGraphicsExtractor extractor, int mouseX, int mouseY,
		float partialTicks)
	{
		ClickGui gui = WURST.getGui();
		int x1 = getX();
		int y1 = getY();
		int x2 = x1 + getWidth();
		int y2 = y1 + getHeight();
		float centerX = (x1 + x2) / 2F;
		float centerY = (y1 + y2) / 2F;

		if(isHovering(mouseX, mouseY))
			gui.setTooltip("");

		// Layered translucent glass: cool tinted body, luminous rim,
		// broad top reflection and a darker lower refraction band.
		extractor.fill(x1 + 3, y1, x2 - 3, y2, 0xB80A1727);
		extractor.fill(x1 + 1, y1 + 3, x2 - 1, y2 - 3, 0xB80A1727);
		extractor.fill(x1 + 4, y1 + 4, x2 - 4, y2 - 4, 0x503B9AB8);
		extractor.fill(x1 + 5, y1 + 5, x2 - 5, y1 + 25, 0x3EFFFFFF);
		extractor.fill(x1 + 5, y1 + 6, x2 - 5, y1 + 7, 0x78FFFFFF);
		extractor.fill(x1 + 6, y1 + 8, x1 + 8, y1 + 22, 0x30FFFFFF);
		extractor.fill(x1 + 5, y2 - 12, x2 - 5, y2 - 5, 0x2814B8E8);
		extractor.fill(x1 + 5, y2 - 5, x2 - 5, y2 - 4, 0x50000000);
		extractor.fill(x1 + 4, y1 + 4, x1 + 5, y2 - 4, 0x70FFFFFF);
		extractor.fill(x2 - 5, y1 + 4, x2 - 4, y2 - 4, 0x507BDCF5);
		RenderUtils.drawBorder2D(extractor, x1 + 1, y1 + 1, x2 - 1,
			y2 - 1, 0xA6BCEEFF);
		RenderUtils.drawBorder2D(extractor, x1 + 3, y1 + 3, x2 - 3,
			y2 - 3, 0x5086DFF8);

		// A soft reflective sweep across the upper-left glass surface.
		extractor.fill(x1 + 10, y1 + 10, x1 + 34, y1 + 11, 0x24FFFFFF);
		extractor.fill(x1 + 10, y1 + 11, x1 + 11, y1 + 28, 0x18FFFFFF);

		// Fine grid and center axes make direction and scale easier to read.
		for(int i = 1; i <= 3; i++)
		{
			int offset = getWidth() * i / 4;
			int gridColor = 0x304DD7F2;
			extractor.fill(x1 + offset, y1 + 6, x1 + offset + 1, y2 - 6,
				gridColor);
			extractor.fill(x1 + 6, y1 + offset, x2 - 6, y1 + offset + 1,
				gridColor);
		}
		extractor.fill((int)centerX, y1 + 5, (int)centerX + 1, y2 - 5,
			0x6079B6C8);
		extractor.fill(x1 + 5, (int)centerY, x2 - 5, (int)centerY + 1,
			0x6079B6C8);

		Matrix3x2fStack matrixStack = extractor.pose();
		matrixStack.pushMatrix();
		matrixStack.translate(centerX, centerY);

		LocalPlayer player = MC.player;
		if(player != null && !hack.isRotateEnabled())
			matrixStack.rotate((180 + player.getYRot()) * Mth.DEG_TO_RAD);

		ClickGuiIcons.drawRadarArrow(extractor, -3, -3, 3, 3);
		matrixStack.popMatrix();

		if(player == null)
			return;

		double mapRadius = Math.max(1, hack.getRadius());
		for(PlayerTrack track : hack.getPlayerTracks())
		{
			double dx = track.getX() - player.getX();
			double dz = track.getZ() - player.getZ();
			double distance = Math.hypot(dx, dz);

			double angleToTarget = Math.atan2(dz, dx);
			double angle = hack.isRotateEnabled()
				? angleToTarget - player.getYRot() * Mth.DEG_TO_RAD
					- Math.PI / 2
				: angleToTarget - Math.PI / 2;

			double mapDistance = Math.min(distance / mapRadius, 1.0)
				* (getWidth() * 0.5 - 9);
			float renderX = (float)(Math.sin(angle) * mapDistance);
			float renderY = (float)(-Math.cos(angle) * mapDistance);

			float dotX = centerX + renderX;
			float dotY = centerY + renderY;
			long age = Math.max(0, System.currentTimeMillis()
				- track.getLastSeen());

			int color;
			if(track == hack.getNearestPlayerTrack())
				color = 0xFFFFD166;
			else if(age < 15000)
				color = 0xFF65D7F2;
			else
				color = 0xA0789AAA;

			float dotSize = track == hack.getNearestPlayerTrack() ? 4 : 3;
			RenderUtils.fill2D(extractor, dotX - dotSize, dotY - dotSize,
				dotX + dotSize, dotY + dotSize, color);
		}

		// Bright center point marks the local player.
		RenderUtils.fill2D(extractor, centerX - 2, centerY - 2,
			centerX + 2, centerY + 2, 0xFFF3F7FA);
	}

	@Override
	public int getDefaultWidth()
	{
		return 112;
	}

	@Override
	public int getDefaultHeight()
	{
		return 160;
	}
}
package net.liukrast.ropeways.client.gui;

import com.simibubi.create.foundation.gui.AllIcons;
import net.liukrast.blocknet.api.client.BlockNetIcon;
import net.liukrast.blocknet.api.client.menu.BlockNetMenu;
import net.liukrast.blocknet.api.client.menu.MenuContext;
import net.liukrast.blocknet.api.client.menu.MenuFooter;
import net.minecraft.network.chat.Component;

public class CableGripMenu implements BlockNetMenu {
    private static final BlockNetIcon CONFIRM = (graphics, context) -> {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(context.x(), context.y(), 0);
        pose.scale(context.scale(), context.scale(), 1);
        AllIcons.I_CONFIRM.render(graphics, 0, 0);
        pose.popPose();
    };

    private MenuContext context;

    @Override
    public void addFooterButtons(MenuFooter footer) {
        footer.add(MenuFooter.Side.RIGHT, Component.translatable("create.action.confirm"), CONFIRM, () -> {
            if (context != null) context.close();
        }).setTooltip(null);
    }

    @Override
    public void init(MenuContext context) {
        this.context = context;
    }
}

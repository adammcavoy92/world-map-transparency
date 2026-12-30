package maptransparency;

import com.google.inject.Provides;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.KeyCode;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.FocusChanged;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetInfo;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.input.MouseManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.*;

@PluginDescriptor(name="World Map Transparency", description="Fade supported maps while moving and hold a key for click-through")
public final class TransparencyPlugin extends Plugin {
    @Inject private Client client;
    @Inject private Options options;
    @Inject private MouseManager mouse;
    @Inject private OverlayManager overlays;
    @Provides Options config(ConfigManager cm) { return cm.getConfig(Options.class); }

    private final Motion motion = new Motion();
    private final ArrayList<Widget> changed = new ArrayList<>();
    private final Layer before = new Layer(true), after = new Layer(false);
    private volatile MapWindow window;
    private volatile float alpha = 1;
    private boolean focused=true;
    private Widget active;
    private BufferedImage scene;
    private Rectangle captured;

    @Override protected void startUp() {
        focused = true;
        MapWindow w = new MapWindow(client.getCanvas());
        window = w;
        mouse.registerMouseListener(0,w);
        mouse.registerMouseWheelListener(0,w);
        overlays.add(before);
        overlays.add(after);
        SwingUtilities.invokeLater(w::start);
    }
    @Override protected void shutDown() {
        MapWindow w=window;
        window=null;
        if (w!=null) {
            mouse.unregisterMouseListener(w);
            mouse.unregisterMouseWheelListener(w);
            w.stop();
        }
        overlays.remove(before);
        overlays.remove(after);
        release();
        motion.reset();
        scene=null;
        captured=null;
        alpha=1;
    }
    @Subscribe public void onFocusChanged(FocusChanged e) {
        focused=e.isFocused();
        if (!focused) {
            release();
            if (window!=null) window.pass=false;
        }
    }
    private void release() {
        for (Widget widget:changed) widget.setNoClickThrough(true);
        changed.clear();
        active=null;
    }
    @SuppressWarnings("deprecation")
    private Widget map() {
        Widget w=client.getWidget(WidgetInfo.WORLD_MAP_VIEW);
        return w==null || w.isHidden() ? null : w;
    }
    @Subscribe public void onClientTick(ClientTick e) {
        var player=client.getLocalPlayer();
        if (player==null) { motion.reset(); alpha=1; }
        else {
            var p=player.getLocalLocation();
            alpha=motion.sample(p.getX(),p.getY(),System.nanoTime(),options.moving(),options.still());
        }
        int key=options.modifier()==Options.Modifier.ALT ? KeyCode.KC_ALT :
            options.modifier()==Options.Modifier.CONTROL ? KeyCode.KC_CONTROL : KeyCode.KC_SHIFT;
        boolean held=player!=null && focused && options.enabled() && client.isKeyPressed(key);
        MapWindow mw=window;
        float movingAlpha=Math.max(10, Math.min(100, options.moving())) / 100f;
        if (player!=null && focused && (client.isKeyPressed(KeyCode.KC_SHIFT) || (mw!=null && mw.shiftDown)))
            alpha=movingAlpha;
        if (mw!=null) {
            mw.movingAlpha=movingAlpha;
            mw.alpha=alpha;
            mw.modifierCode=options.modifier()==Options.Modifier.ALT ? java.awt.event.KeyEvent.VK_ALT :
                options.modifier()==Options.Modifier.CONTROL ? java.awt.event.KeyEvent.VK_CONTROL : java.awt.event.KeyEvent.VK_SHIFT;
            mw.enabled=player!=null && options.enabled();
            mw.pass=held;
            mw.width=client.getCanvasWidth();
            mw.height=client.getCanvasHeight();
        }
        Widget m=held ? map() : null;
        if (m!=null) {
            var p=client.getMouseCanvasPosition();
            if (!m.getBounds().contains(p.getX(),p.getY())) m=null;
        }
        if (m!=active) release();
        if (m!=null) {
            active=m;
            int group=m.getId()>>>16;
            Widget w=m;
            for (int i=0;i<16 && w!=null && w.getId()>>>16==group;i++,w=w.getParent()) {
                if (w.getNoClickThrough()) {
                    if (!changed.contains(w)) changed.add(w);
                    w.setNoClickThrough(false);
                }
            }
        }
    }

    // Restore part of the pre-interface scene on software. For GPU mode the
    // 3D scene is separate, so reduce the interface alpha instead.
    private final class Layer extends Overlay {
        final boolean under;
        Layer(boolean under) {
            this.under=under;
            setPosition(OverlayPosition.DYNAMIC);
            setLayer(under ? OverlayLayer.UNDER_WIDGETS : OverlayLayer.ABOVE_WIDGETS);
        }
        @Override public Dimension render(Graphics2D graphics) {
            if (!under && window!=null) window.paint(graphics);
            if (under) captured=null;
            if (alpha>=1) return null;
            Widget w=map();
            if (w==null) return null;
            var buffer=client.getBufferProvider();
            if (buffer==null) return null;
            Rectangle r=w.getBounds().intersection(new Rectangle(buffer.getWidth(),buffer.getHeight()));
            if (r.isEmpty()) return null;
            if (under) {
                if (!client.isGpu()) {
                    if (scene==null || scene.getWidth()!=r.width || scene.getHeight()!=r.height)
                        scene=new BufferedImage(r.width,r.height,BufferedImage.TYPE_INT_RGB);
                    scene.setRGB(0,0,r.width,r.height,buffer.getPixels(),r.y*buffer.getWidth()+r.x,buffer.getWidth());
                }
                captured=r;
            } else if (r.equals(captured)) {
                Graphics2D g=(Graphics2D)graphics.create();
                try {
                    if (client.isGpu()) {
                        g.setComposite(AlphaComposite.DstOut.derive(1-alpha));
                        g.setColor(Color.WHITE);
                        g.fill(r);
                    } else if (scene!=null) {
                        g.setComposite(AlphaComposite.SrcOver.derive(1-alpha));
                        g.drawImage(scene,r.x,r.y,null);
                    }
                } finally { g.dispose(); }
                captured=null;
            }
            MapWindow mw=window;
            return null;
        }
    }
}

package maptransparency;

import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import javax.swing.*;
import net.runelite.client.input.MouseWheelListener;

// Only the owned, in-client Reimagined window is eligible. No private
// fields, external plugin dependencies, OS hooks or synthetic game input.
final class MapWindow extends net.runelite.client.input.MouseAdapter implements MouseWheelListener {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(MapWindow.class);
    private final Canvas canvas;
    private final Timer timer=new Timer(32,e->update());
    volatile boolean pass,stopped;
    volatile int width,height;
    volatile float alpha=1;
    private JWindow win;
    private Component view;
    private float original;
    private boolean shaped;
    private volatile Rectangle bounds;
    private BufferedImage front,back;
    private Point grab;
    private int poll;

    MapWindow(Canvas canvas) { this.canvas=canvas; }
    volatile int modifierCode=KeyEvent.VK_SHIFT;
    volatile boolean enabled;
    private int down;
    volatile boolean shiftDown;
    volatile float movingAlpha=.65f;
    float displayAlpha() { return shiftDown ? movingAlpha : alpha; }
    private boolean warned;
    private final KeyAdapter keys=new KeyAdapter() {
        @Override public void keyPressed(KeyEvent e) {
            if (e.getKeyCode()==KeyEvent.VK_SHIFT) shiftDown=true;
            if (enabled && e.getKeyCode()==modifierCode && down==0) {
                down=e.getKeyCode();
                update();
            }
        }
        @Override public void keyReleased(KeyEvent e) {
            if (e.getKeyCode()==KeyEvent.VK_SHIFT) shiftDown=false;
            if (down==e.getKeyCode()) {
                down=0;
                pass=false;
                update();
            }
        }
    };
    private final FocusAdapter focus=new FocusAdapter() {
        @Override public void focusLost(FocusEvent e) {
            shiftDown=false;
            down=0;
            pass=false;
            grab=null;
            update();
        }
    };
    void start() {
        if (stopped) return;
        canvas.addKeyListener(keys);
        canvas.addFocusListener(focus);
        timer.start();
    }
    boolean requested() { return enabled && (pass || down==modifierCode); }
    static Rectangle sliver() { return new Rectangle(0,0,1,1); }
    void stop() {
        stopped=true;
        pass=false;
        if (SwingUtilities.isEventDispatchThread()) reset();
        else SwingUtilities.invokeLater(this::reset);
    }
    private static Component find(Component c) {
        if (c.getClass().getName().equals("com.hdmapreforged.MapView")) return c;
        if (c instanceof Container)
            for (Component child:((Container)c).getComponents()) {
                Component match=find(child);
                if (match!=null) return match;
            }
        return null;
    }
    private void reset() {
        if (stopped) {
            timer.stop();
            canvas.removeKeyListener(keys);
            canvas.removeFocusListener(focus);
        }
        bounds=null;
        grab=null;
        if (win!=null && win.isDisplayable()) {
            if (shaped) win.setShape(null);
            if (win.getOpacity()!=original) win.setOpacity(original);
        }
        shaped=false;
        win=null;
        view=null;
        synchronized(this) { front=back=null; }
    }
    private void update() {
        if (stopped || !canvas.isShowing()) { reset(); return; }
        if (win!=null && (!win.isShowing() || !view.isShowing())) reset();
        if (win==null) {
            if ((poll++ % 5)!=0) return;
            Window owner=SwingUtilities.getWindowAncestor(canvas);
            if (owner==null) return;
            for (Window child:owner.getOwnedWindows()) {
                if (!(child instanceof JWindow) || !child.isShowing() || child.getShape()!=null) continue;
                Component found=find(child);
                if (found!=null && found.isShowing()) {
                    win=(JWindow)child;
                    view=found;
                    original=win.getOpacity();
                    break;
                }
            }
        }
        if (win==null) return;
        try {
            GraphicsDevice device=win.getGraphicsConfiguration().getDevice();
            if (device.getFullScreenWindow()==win) { reset(); return; }
            float opacity=displayAlpha();
            if (device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.TRANSLUCENT)
                    && win.getOpacity()!=opacity) win.setOpacity(opacity);
            if ((!requested() && grab==null) || !win.getOwner().isActive() ||
                    !device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSPARENT)) {
                if (shaped) { win.setShape(null); shaped=false; bounds=null; grab=null; }
                return;
            }
            if (width<=0 || height<=0 || canvas.getWidth()<1 || canvas.getHeight()<1) return;
            Point p=view.getLocationOnScreen(), origin=canvas.getLocationOnScreen();
            double sx=(double)width/canvas.getWidth(), sy=(double)height/canvas.getHeight();
            int w=view.getWidth(),h=view.getHeight();
            if (w<=0 || h<=0) return;
            Rectangle r=new Rectangle((int)Math.round((p.x-origin.x)*sx),(int)Math.round((p.y-origin.y)*sy),
                    (int)Math.round(w*sx),(int)Math.round(h*sy));
            if (r.isEmpty()) return;
            if (back==null || back.getWidth()!=w || back.getHeight()!=h)
                back=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g=back.createGraphics();
            try {
                g.setClip(0,0,w,h);
                g.setComposite(AlphaComposite.Clear);
                g.fillRect(0,0,w,h);
                g.setComposite(AlphaComposite.SrcOver);
                view.printAll(g);
            } finally { g.dispose(); }
            synchronized(this) {
                BufferedImage previous=front;
                front=back; back=previous;
                bounds=r;
            }
            if (!shaped) { win.setShape(sliver()); shaped=true; }
        } catch (RuntimeException ex) {
            if (!warned) {
                LOG.warn("Unable to update the Reimagined map window", ex);
                warned=true;
            }
            reset();
        }
    }
    synchronized void paint(Graphics2D graphics) {
        Rectangle r=bounds;
        if (front==null || r==null || stopped) return;
        Graphics2D g=(Graphics2D)graphics.create();
        try {
            g.setComposite(AlphaComposite.SrcOver.derive(displayAlpha()));
            g.drawImage(front,r.x,r.y,r.width,r.height,null);
            g.setComposite(AlphaComposite.SrcOver);
            g.setColor(new Color(12,32,37,230));
            g.fillRoundRect(r.x+8,r.y+8,148,24,8,8);
            g.setColor(new Color(120,245,207));
            g.setFont(new Font("Dialog", Font.BOLD, 12));
            g.drawString("CLICK-THROUGH",r.x+19,r.y+25);
        } finally { g.dispose(); }
    }
    private boolean inside(MouseEvent e) {
        Rectangle r=bounds;
        return !stopped && shaped && r!=null && r.contains(e.getPoint()) && !e.isConsumed();
    }
    private Point local(MouseEvent e, Point origin) {
        return new Point((e.getX()-origin.x)*view.getWidth()/bounds.width,
                         (e.getY()-origin.y)*view.getHeight()/bounds.height);
    }
    private void middle(MouseEvent e) {
        Point p=local(e,grab);
        e.consume();
        view.dispatchEvent(new MouseEvent(view,e.getID(),e.getWhen(),e.getModifiersEx(),
                p.x,p.y,e.getXOnScreen(),e.getYOnScreen(),e.getClickCount(),false,e.getButton()));
    }
    @Override public MouseEvent mousePressed(MouseEvent e) {
        if (e.getButton()==MouseEvent.BUTTON2 && inside(e)) {
            grab=bounds.getLocation(); middle(e);
        }
        return e;
    }
    @Override public MouseEvent mouseDragged(MouseEvent e) {
        if (grab!=null && (e.getModifiersEx() & MouseEvent.BUTTON2_DOWN_MASK)!=0) middle(e);
        return e;
    }
    @Override public MouseEvent mouseReleased(MouseEvent e) {
        if (grab!=null && e.getButton()==MouseEvent.BUTTON2) { middle(e); grab=null; }
        return e;
    }
    @Override public MouseWheelEvent mouseWheelMoved(MouseWheelEvent e) {
        if (inside(e)) {
            Point p=local(e,bounds.getLocation());
            e.consume();
            view.dispatchEvent(new MouseWheelEvent(view,e.getID(),e.getWhen(),e.getModifiersEx(),
                p.x,p.y,e.getXOnScreen(),e.getYOnScreen(),e.getClickCount(),false,
                e.getScrollType(),e.getScrollAmount(),e.getWheelRotation(),e.getPreciseWheelRotation()));
        }
        return e;
    }
}

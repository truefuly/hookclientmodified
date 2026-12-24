package hook.feature;

/**
 * What DaniSMP Autosell does and when, without any Minecraft class: the module hands it the game as a World, the test a
 * simulated one. Everything runs on the client thread, times are in milliseconds.
 */
public final class AutoSellLogic {
    /** The sell menu: five rows, only the first three take items. */
    static final int TOP = 45, FILL = 27, MINE = 36;
    static final long GAP = 150, GAP_MOST = 1000, JOIN_WAIT = 1000, CONTENT_WAIT = 300;
    private static final long[] RETRY = {1500, 3000, 6000, 12000};
    private static final long RETURN_WAIT = 250, RETURN_MOST = 8000;
    private static final String TITLE = "itemsverkaufen";

    /** The game as this logic sees it. Items are only compared with same() and kept with copy(). */
    public interface World {
        long now();

        /** Player, level, game mode and connection are all there. */
        boolean ready();

        /** Another object for every connection. */
        Object session();

        boolean dead();

        /** Tabbed out or minimized. */
        boolean away();

        /** Any screen is open. */
        boolean screen();

        /** The open chest or other container, a new object for every one that opens. null: none (the own inventory does not count). */
        Object menu();

        int size();

        int stateId();

        String title();

        /** null when the slot is empty. */
        Object item(int slot);

        int count(int slot);

        boolean same(Object a, Object b);

        Object copy(Object item);

        void command();

        void shiftClick(int slot);

        /** Closes the open container or inventory like Esc. */
        void close();
    }

    /** Lets a number of things through at once and then one after the other. */
    static final class Bucket {
        private final double most, perMs;
        private double left;
        private long at;

        Bucket(double most, double perMs) {
            this.most = most;
            this.perMs = perMs;
            this.left = most;
        }

        void fill(long now) {
            this.left = this.most;
            this.at = now;
        }

        boolean take(long now) {
            this.left = Math.min(this.most, this.left + Math.max(0, now - this.at) * this.perMs);
            this.at = now;
            if (this.left < 1) return false;
            this.left--;
            return true;
        }
    }

    /** The last click on one of the 36 own slots and what came of it. */
    private static final class Click {
        Object item;
        int count, before, fails;
        long at, next;
        /** The answer to the click is still open. */
        boolean open;
    }

    private final Bucket commands = new Bucket(6, 1.0 / 1050), clicks = new Bucket(72, 36.0 / 1000);
    private final Click[] mine = new Click[MINE];
    /** Items the server took and did not give back. */
    private final java.util.List<Object> good = new java.util.ArrayList<>();
    private boolean on, fresh, awaiting, clean, sell, checked, joined;
    /** Stacks in the open menu, and in the last one that counted as a sale. */
    private int filled, counted;
    private Object session, menu;
    private long startAt, sentAt, readyAt, openedAt, closedAt, answer = GAP;
    private int tries, doubts;
    private int sales;
    private String state = "Starting";

    public boolean on() {
        return this.on;
    }

    public int sales() {
        return this.sales;
    }

    public String state() {
        return this.state;
    }

    public void start() {
        if (this.on) return;
        this.on = true;
        this.fresh = true;
        this.sales = 0;
        this.forget();
        this.state = "Starting";
    }

    /** Leaves the open menu alone. */
    public void stop() {
        this.on = false;
        this.forget();
    }

    /** A new server counts commands from zero. Called for every login, also while the module is off. */
    public void joined() {
        this.joined = true;
    }

    private void forget() {
        this.awaiting = this.clean = this.sell = this.checked = false;
        this.menu = null;
        this.filled = this.counted = 0;
        this.tries = this.doubts = 0;
        this.good.clear();
        java.util.Arrays.fill(this.mine, null);
    }

    public void run(World w) {
        if (!this.on) return;
        if (!w.ready()) {
            this.state = "Waiting for a server";
            this.session = null;
            return;
        }
        long now = w.now();
        if (this.joined || this.session != w.session()) {
            this.joined = false;
            this.session = w.session();
            this.forget();
            this.commands.fill(now);
            this.clicks.fill(now);
            this.readyAt = 0;
            this.answer = GAP;
            this.startAt = this.fresh ? now : now + JOIN_WAIT;
        }
        this.fresh = false;
        if (now < this.startAt) {
            this.state = "Joining";
            return;
        }
        if (w.dead()) {
            this.state = "You are dead";
            this.awaiting = false;
            return;
        }
        Object open = w.menu();
        if (open != this.menu) this.changed(w, open, now);
        if (open != null && this.sell) {
            this.fill(w, now);
            return;
        }
        if (open != null || w.screen()) {
            if (!w.away()) {
                this.clean = false;
                this.readyAt = Math.max(this.readyAt, now + GAP); // the packet that closes it must not close the sell menu
                this.state = "Waiting for you to close the menu";
                return;
            }
            // tabbed out: a container is in the way of the next one, everything else is replaced by the sell menu
            if (open != null) {
                w.close();
                this.changed(w, w.menu(), now);
                this.readyAt = Math.max(this.readyAt, now + GAP);
                this.state = "Closing the menu";
                return;
            }
        }
        this.ask(w, now);
    }

    /** Another container is open than the last time, or none. */
    private void changed(World w, Object open, long now) {
        // closed by the player or the server: that is a sale too, and the next command has to wait just the same
        if (this.menu != null && this.sell) this.sold(now);
        this.menu = open;
        this.sell = this.checked = false;
        if (open == null) return;
        this.openedAt = now;
        this.sell = w.size() == TOP + MINE && (named(w.title()) || this.awaiting && this.clean);
        if (!this.sell) return;
        if (this.awaiting) this.answer = Math.max(GAP, Math.min(GAP_MOST, now - this.sentAt));
        this.awaiting = false;
        this.tries = 0;
    }

    private void sold(long now) {
        this.sell = false;
        this.closedAt = now;
        this.readyAt = now + this.answer;
        this.counted = this.filled;
        if (this.filled > 0) this.sales++;
        this.filled = 0;
    }

    /** No sell menu is open: asks for one, but never right behind the clicks and never faster than the server allows. */
    private void ask(World w, long now) {
        if (now < this.readyAt) {
            this.state = "Selling";
            return;
        }
        if (this.awaiting && now - this.sentAt < RETRY[Math.min(this.tries, RETRY.length - 1)]) {
            this.state = this.tries == 0 ? "Opening the sell menu" : "No answer, trying again";
            return;
        }
        if (!this.commands.take(now)) {
            this.state = "Waiting, too many commands";
            return;
        }
        if (this.awaiting) this.tries++;
        this.awaiting = this.clean = true;
        this.sentAt = now;
        this.state = "Opening the sell menu";
        w.command();
    }

    private void fill(World w, long now) {
        if (w.stateId() == 0 && now - this.openedAt < CONTENT_WAIT) {
            this.state = "Opening the sell menu";
            return;
        }
        if (!this.checked) {
            this.checked = true;
            this.lastMenu(w, now);
        }
        this.state = "Selling items";
        for (int i = 0; i < MINE; i++) {
            if (this.full(w)) break;
            Object item = w.item(TOP + i);
            Click c = this.mine[i];
            if (item == null) {
                // gone for good: the server had more than enough time to give it back
                if (c != null && now - c.at > 2 * GAP_MOST) this.mine[i] = null;
                continue;
            }
            if (c != null && !w.same(c.item, item)) c = this.mine[i] = null;
            if (c != null) {
                if (this.amount(w, item) > c.before) c.next = 0;
                else if (c.open) this.returned(w, c, now);
                c.open = false;
                if (now < c.next) continue;
            }
            if (!this.clicks.take(now)) break;
            if (c == null) c = this.mine[i] = new Click();
            c.item = w.copy(item);
            c.count = w.count(TOP + i);
            c.before = this.amount(w, item);
            c.at = now;
            c.open = true;
            w.shiftClick(TOP + i);
        }
        this.filled = 0;
        for (int i = 0; i < FILL; i++) if (w.item(i) != null) this.filled++;
        if (!this.full(w)) return;
        // items that came back before are only in the menu once the server had time to give them back again
        for (Click c : this.mine) if (c != null && c.fails > 0 && c.open && now - c.at < this.answer) return;
        // clicked long enough ago and still in the menu: the server takes this item
        for (Click c : this.mine) {
            if (c == null || !c.open || now - c.at < this.answer || this.good(w, c.item) || this.amount(w, c.item) == 0) continue;
            if (this.good.size() >= 64) this.good.remove(0);
            this.good.add(c.item);
        }
        w.close();
        this.sold(now);
        this.menu = w.menu();
        this.state = "Selling";
    }

    /** The items clicked just before the last menu closed: exactly the same stack in the same slot was not sold. */
    private void lastMenu(World w, long now) {
        int same = 0, open = 0;
        for (int i = 0; i < MINE; i++) {
            Click c = this.mine[i];
            if (c == null || !c.open) continue;
            open++;
            if (this.unsure(w, c, i)) same++;
        }
        // a fast farm fills the slots with the same stacks again: fine for items that were sold before, but not forever
        this.doubts = open > 0 && same == open ? this.doubts + 1 : 0;
        if (this.doubts >= 4) this.good.clear();
        int back = 0;
        for (int i = 0; i < MINE; i++) {
            Click c = this.mine[i];
            if (c == null) continue;
            Object item = w.item(TOP + i);
            boolean there = item != null && w.same(c.item, item);
            if (c.open) {
                there = this.unsure(w, c, i) && !this.good(w, c.item);
                if (there) {
                    this.returned(w, c, now);
                    back++;
                }
                c.open = false;
            }
            if (there) c.before = this.amount(w, item);
            else this.mine[i] = null;
        }
        if (this.counted > 0 && back >= this.counted) this.sales--; // nothing at all was taken
        this.counted = 0;
    }

    /** The same stack is there again and the server had no time to answer the click before the menu closed. */
    private boolean unsure(World w, Click c, int i) {
        Object item = w.item(TOP + i);
        return item != null && w.same(c.item, item) && w.count(TOP + i) == c.count && c.at + this.answer > this.closedAt;
    }

    private boolean good(World w, Object item) {
        for (Object g : this.good) if (w.same(g, item)) return true;
        return false;
    }

    private void returned(World w, Click c, long now) {
        this.good.removeIf(g -> w.same(g, c.item));
        c.next = now + Math.min(RETURN_MOST, RETURN_WAIT << Math.min(c.fails, 5));
        c.fails++;
    }

    private boolean full(World w) {
        for (int i = 0; i < FILL; i++) if (w.item(i) == null) return false;
        return true;
    }

    private int amount(World w, Object item) {
        int n = 0;
        for (int i = 0; i < TOP; i++) {
            Object there = w.item(i);
            if (there != null && w.same(there, item)) n += w.count(i);
        }
        return n;
    }

    /** ITEMS VERKAUFEN in any lettering, also the small capitals servers like to use. */
    static boolean named(String title) {
        if (title == null) return false;
        StringBuilder b = new StringBuilder();
        String plain = java.text.Normalizer.normalize(title, java.text.Normalizer.Form.NFKD);
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            if (c == '\u00a7') { // colour code
                i++;
                continue;
            }
            int at = SMALL.indexOf(c);
            if (at >= 0) c = PLAIN.charAt(at);
            c = Character.toLowerCase(c);
            if (c >= 'a' && c <= 'z') b.append(c);
        }
        return b.indexOf(TITLE) >= 0;
    }

    private static final String SMALL = "\u1d00\u0299\u1d04\u1d05\u1d07\ua730\u0262\u029c\u026a\u1d0a\u1d0b\u029f\u1d0d\u0274\u1d0f\u1d18\ua7af\u0280\ua731\u1d1b\u1d1c\u1d20\u1d21\u028f\u1d22";
    private static final String PLAIN = "abcdefghijklmnopqrstuvwyz";

    /** The key: two presses within three seconds switch it on, one switches it off. A held key is one press. */
    public static final class Key {
        static final long TIME = 3000;
        private boolean held;
        private long first = Long.MIN_VALUE;

        /** usable = the press counts (nobody is typing). true: switch the module over. */
        public boolean press(long now, boolean on, boolean usable) {
            boolean again = this.held;
            this.held = true;
            if (again || !usable) return false;
            if (on || this.waiting(now)) {
                this.first = Long.MIN_VALUE;
                return true;
            }
            this.first = now;
            return false;
        }

        public void release() {
            this.held = false;
        }

        public boolean waiting(long now) {
            return this.first != Long.MIN_VALUE && now - this.first <= TIME;
        }

        public void clear() {
            this.first = Long.MIN_VALUE;
        }
    }
}

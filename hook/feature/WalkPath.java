package hook.feature;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import net.minecraft.class_638;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_3486;
import net.minecraft.class_2246;
import net.minecraft.class_2680;

/** The way of the fighting bots over the ground: walk, jump up one block, drop down a few. Keeps away from lava, fire and holes. */
final class WalkPath {
    private WalkPath() {
    }

    private record Node(class_2338 spot, double cost, double all, Node from1) implements Comparable<Node> {
        @Override
        public int compareTo(Node o) {
            return Double.compare(this.all, o.all);
        }
    }

    static boolean lava(class_2680 s) {
        return s.method_26227().method_15767(class_3486.field_15518);
    }

    static boolean bad(class_2680 s) {
        return lava(s) || s.method_27852(class_2246.field_10036) || s.method_27852(class_2246.field_22089) || s.method_27852(class_2246.field_10092) || s.method_27852(class_2246.field_10029) || s.method_27852(class_2246.field_16999) || s.method_27852(class_2246.field_10343) || s.method_27852(class_2246.field_27879);
    }

    static boolean open(class_638 w, class_2338 p) {
        class_2680 s = w.method_8320(p);
        return !bad(s) && s.method_26220(w, p).method_1110();
    }

    static boolean floor(class_638 w, class_2338 p) {
        class_2680 s = w.method_8320(p);
        return !bad(s) && !s.method_26220(w, p).method_1110();
    }

    static boolean stand(class_638 w, class_2338 feet) {
        return open(w, feet) && open(w, feet.method_10084()) && floor(w, feet.method_10074());
    }

    private static double far(class_2338 a, class_2338 b) {
        double x = a.method_10263() - b.method_10263(), y = a.method_10264() - b.method_10264(), z = a.method_10260() - b.method_10260();
        return Math.sqrt(x * x + y * y * 1.5 + z * z);
    }

    /** The spots on the way, as near as it gets when there is no way all the way. Empty = nothing better than here. */
    static List<class_2338> find(class_638 w, class_2338 start, class_2338 goal, double near, int deep) {
        PriorityQueue<Node> open = new PriorityQueue<>();
        Map<Long, Double> best = new HashMap<>();
        Node first = new Node(start, 0.0, far(start, goal), null), closest = first;
        open.add(first);
        best.put(start.method_10063(), 0.0);
        for (int n = 0; n < 1400 && !open.isEmpty(); n++) {
            Node a = open.poll();
            if (best.get(a.spot.method_10063()) < a.cost - 1.0e-6) continue;
            if (far(a.spot, goal) < far(closest.spot, goal)) closest = a;
            if (far(a.spot, goal) <= near) break;
            for (class_2350 d : class_2350.class_2353.field_11062) {
                class_2338 q = a.spot.method_10093(d);
                class_2338 to = null;
                double cost = 1.0;
                if (stand(w, q)) to = q;
                else if (stand(w, q.method_10084()) && open(w, a.spot.method_10086(2))) {
                    to = q.method_10084();
                    cost = 1.8;
                } else if (open(w, q) && open(w, q.method_10084())) {
                    for (int k = 1; k <= deep; k++) {
                        if (!open(w, q.method_10087(k))) break;
                        if (floor(w, q.method_10087(k + 1))) {
                            to = q.method_10087(k);
                            cost = 1.0 + k * 0.5;
                            break;
                        }
                    }
                }
                if (to == null) continue;
                double g = a.cost + cost;
                Double old = best.get(to.method_10063());
                if (old != null && old <= g) continue;
                best.put(to.method_10063(), g);
                open.add(new Node(to, g, g + far(to, goal), a));
            }
        }
        List<class_2338> out = new ArrayList<>();
        for (Node n = closest; n.from1 != null; n = n.from1) out.add(n.spot);
        Collections.reverse(out);
        return out;
    }
}

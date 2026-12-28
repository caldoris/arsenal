package caldoris.arsenal.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

public final class NearestCollector<T> {
    private final int limit;
    private final PriorityQueue<Entry<T>> heap;

    public NearestCollector(int limit) {
        this.limit = Math.max(1, limit);
        this.heap = new PriorityQueue<>(Comparator.comparingDouble((Entry<T> e) -> e.distanceSq).reversed());
    }

    public void offer(T item, double distanceSq) {
        if (heap.size() < limit) {
            heap.add(new Entry<>(item, distanceSq));
        } else if (!heap.isEmpty() && distanceSq < heap.peek().distanceSq) {
            heap.poll();
            heap.add(new Entry<>(item, distanceSq));
        }
    }

    public List<Entry<T>> resultsSortedNearestFirst() {
        List<Entry<T>> list = new ArrayList<>(heap);
        list.sort(Comparator.comparingDouble(e -> e.distanceSq));
        return list;
    }

    public record Entry<T>(T value, double distanceSq) {
    }
}

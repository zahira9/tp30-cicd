package ma.uca.mlia.app;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Service;

@Service
public class ProductService {

    private final Map<Long, Product> store = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public List<Product> findAll() {
        return store.values().stream()
                .sorted((a, b) -> Long.compare(a.id(), b.id()))
                .toList();
    }

    public Optional<Product> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    public Product create(Product input) {
        long id = sequence.incrementAndGet();
        Product saved = new Product(id, input.name(), input.price());
        store.put(id, saved);
        return saved;
    }

    public Optional<Product> update(Long id, Product input) {
        return Optional.ofNullable(store.computeIfPresent(id, (key, existing) -> new Product(key, input.name(), input.price())));
    }

    public boolean delete(Long id) {
        return store.remove(id) != null;
    }
}

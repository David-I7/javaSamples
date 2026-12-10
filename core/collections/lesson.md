# Collections Framework

All examples target Java 25 LTS and compile without preview flags.

## Table of contents

- [1. Collection hierarchy and sequenced collections](#1-collection-hierarchy-and-sequenced-collections)
- [2. Iterators and live collection views](#2-iterators-and-live-collection-views)
- [3. `ArrayList` vs `LinkedList` vs `ArrayDeque`](#3-arraylist-vs-linkedlist-vs-arraydeque)
- [4. `HashMap` internals and hashing traps](#4-hashmap-internals-and-hashing-traps)
- [5. Specialized sets and maps](#5-specialized-sets-and-maps)
- [6. Sorted structures and binary heaps](#6-sorted-structures-and-binary-heaps)
- [7. `Comparable`, `Comparator`, and sorting](#7-comparable-comparator-and-sorting)
- [8. Unmodifiable views vs immutable collections](#8-unmodifiable-views-vs-immutable-collections)
- [9. Fail-fast iterators and concurrent collections](#9-fail-fast-iterators-and-concurrent-collections)
- [10. Complexity and memory tradeoffs](#10-complexity-and-memory-tradeoffs)
- [Exercises](#exercises)

## 1. Collection hierarchy and sequenced collections

Java splits the framework into two root hierarchies: `Collection<E>` (which extends `Iterable<E>`) and `Map<K, V>`. `Map` does not extend `Collection`, because a map stores key-value pairs rather than single elements. You bridge between them using `Map`'s three collection views: `keySet()`, `values()`, and `entrySet()`.

Before Java 21, getting the first or last element of an ordered collection was inconsistent. `List` used `get(0)` and `get(size() - 1)`, `Deque` used `getFirst()` and `getLast()`, `SortedSet` used `first()` and `last()`, and `LinkedHashSet` had no direct way to fetch the last element at all.

Java 21 added three interfaces to unify encounter order:

```
Iterable<E>
 └── Collection<E>
      ├── SequencedCollection<E>
      │    ├── List<E>
      │    ├── Deque<E> (also extends Queue<E>)
      │    └── SequencedSet<E> (extends Set<E>)
      │         └── SortedSet<E> -> NavigableSet<E>
      ├── Set<E>
      └── Queue<E>

Map<K, V>
 └── SequencedMap<K, V>
      └── SortedMap<K, V> -> NavigableMap<K, V>
```

`SequencedCollection<E>` adds:

- `getFirst()`, `getLast()`
- `addFirst(E)`, `addLast(E)`
- `removeFirst()`, `removeLast()`
- `reversed()`, which returns a reverse-ordered **view** of the same collection without copying elements.

`SequencedMap<K, V>` adds `firstEntry()`, `lastEntry()`, `pollFirstEntry()`, `pollLastEntry()`, `putFirst(K, V)`, `putLast(K, V)`, `reversed()`, and sequenced views (`sequencedKeySet()`, `sequencedValues()`, `sequencedEntrySet()`).

Watch out for `UnsupportedOperationException`. Calling `addFirst()` on a `TreeSet` or `putFirst()` on a `TreeMap` compiles because both implement the sequenced interfaces, but throws at runtime because a sorted structure decides element position by comparator, not by caller choice.

## 2. Iterators and live collection views

### `Iterable` and `Iterator`

The enhanced `for` loop (`for (var x : items)`) compiles to an `Iterator` loop calling `hasNext()` and `next()`. An `Iterator` also exposes `remove()`, which deletes the last element returned by `next()` safely during traversal.

Two common mistakes with `Iterator`:

1. Calling `remove()` before `next()`, or calling `remove()` twice without an intervening `next()`, throws `IllegalStateException`.
2. Modifying the collection directly during a `for-each` loop (`list.remove(x)`) triggers `ConcurrentModificationException` (covered in section 8). For conditional deletion, prefer `collection.removeIf(predicate)`. On `ArrayList`, `removeIf` does a single `O(n)` compaction pass instead of shifting the tail on every removal, which would be `O(n^2)`.

### Backed views

Several standard methods return a **live view** backed by the original collection, not an independent copy:

- `list.subList(from, to)`
- `map.keySet()`, `map.values()`, `map.entrySet()`
- `sequenced.reversed()`
- `navigableMap.subMap(...)`, `headMap(...)`, `tailMap(...)`

Mutations flow both ways. Removing a key from `map.keySet()` removes that entry from the map. Clearing `list.subList(2, 5)` deletes indices 2 through 4 from the parent list.

Views also have two sharp edges:

1. **Structural modification of the parent invalidates `subList`.** If you add or remove elements directly on the backing `ArrayList` while holding a `subList`, the next operation on the `subList` throws `ConcurrentModificationException`.
2. **Views retain the whole backing structure in memory.** Holding onto a 3-element `subList` of a 10-million-element `ArrayList` prevents GC from collecting the 10-million-element array. If you need a detached slice, copy it with `new ArrayList<>(list.subList(0, 3))` or `List.copyOf(...)`.

## 3. `ArrayList` vs `LinkedList` vs `ArrayDeque`

Textbook Big-O tables make `LinkedList` look competitive because middle insertion is `O(1)` once you hold a node reference. In real Java programs, `LinkedList` is almost always the wrong choice.

### `ArrayList`

`ArrayList` wraps a contiguous `Object[]` array. When it fills up, `grow()` allocates a new array at `1.5x` capacity (`oldCapacity + (oldCapacity >> 1)`) and copies references with `System.arraycopy`, giving amortized `O(1)` append.

Contiguous memory matters on modern CPUs. Iterating an `ArrayList` streams through L1/L2 cache lines sequentially. If you know the approximate final size ahead of time, pass it to `new ArrayList<>(expectedSize)` to skip intermediate reallocations and copies.

### Why `LinkedList` loses in practice

`LinkedList` is a doubly linked list. Every element allocates a separate `Node` object (object header + `item` reference + `prev` reference + `next` reference, roughly 24 bytes per node on a 64-bit JVM with compressed oops, compared to 4 bytes per slot in an `ArrayList`).

Those nodes scatter across the heap, causing CPU cache misses on every hop. Even middle insertion requires walking to the index in `O(n)` first unless you already hold a `ListIterator`. For a queue or deque, `ArrayDeque` beats `LinkedList` on both speed and memory.

### `ArrayDeque`

`ArrayDeque` implements `Deque` (and `Queue`) using a resizable circular array (ring buffer) with `head` and `tail` indices. Both ends support amortized `O(1)` `addFirst`, `addLast`, `removeFirst`, and `removeLast` with zero per-element node allocation.

Use `ArrayDeque` as both your default FIFO queue (`offerLast` / `pollFirst`) and your default LIFO stack (`push` / `pop`). Avoid `java.util.Stack`: it extends `Vector`, synchronizes every single method call on a coarse lock, and leaks indexed `Vector` methods that violate stack discipline.

One quirk of `ArrayDeque`: it rejects `null` elements because `pollFirst()` and `peekFirst()` use `null` to signal an empty deque.

## 4. `HashMap` internals and hashing traps

`HashMap` is the workhorse of Java collections. Knowing its internal layout prevents subtle bugs and performance cliffs.

### Buckets, hash perturbation, and resizing

1. **Power-of-2 table size.** The internal `Node<K,V>[] table` always has a length that is a power of 2 (default initial capacity `16`). That lets `HashMap` compute the bucket index with a bitwise AND instead of modulo: `(table.length - 1) & hash`.
2. **Hash spreading.** Because `(n - 1) & hash` only looks at the low bits of `hashCode()`, `HashMap` mixes the upper 16 bits into the lower 16 bits: `(h = key.hashCode()) ^ (h >>> 16)`. Poor hash codes that vary only in high bits still distribute across buckets.
3. **Load factor and resizing.** Default load factor is `0.75`. When `size > capacity * 0.75` (12 entries for capacity 16), the table doubles in size and rehashes all entries. If you are inserting `N` entries, allocate with `HashMap.newHashMap(N)` (added in Java 19). Calling `new HashMap<>(N)` directly is a classic mistake: `new HashMap<>(100)` rounds up to 128 and resizes at 96 entries. `HashMap.newHashMap(100)` computes the right initial capacity (`ceil(100 / 0.75)`) so zero resizes happen.

### Collision handling and treeification

Each bucket starts as a singly linked list of `Node` objects. Under heavy hash collisions (or a HashDoS attack), linked lists degrade lookup from `O(1)` to `O(n)`.

Since Java 8, `HashMap` converts a bucket's linked list into a balanced Red-Black tree (`TreeNode`) when two conditions hold:

- The bucket reaches `TREEIFY_THRESHOLD = 8` entries, AND
- The overall table capacity is at least `MIN_TREEIFY_CAPACITY = 64` (otherwise `HashMap` resizes the table first to see if the collision spreads out).

Lookup in a treeified bucket drops to `O(log n)`. If removals shrink a treeified bucket down to `UNTREEIFY_THRESHOLD = 6`, it converts back to a linked list. If keys implement `Comparable`, the tree orders colliding keys with `compareTo`; otherwise it falls back to class name and `System.identityHashCode`.

### The mutable key trap

If you put a mutable object into a `HashMap` (or `HashSet`) and then mutate a field that participates in `hashCode()` or `equals()`, the entry stays stranded in its old bucket. Subsequent `get(key)` and `remove(key)` calls hash to the new bucket and return `null`, even though the entry is still sitting inside `entrySet()` and `containsValue(...)`.

Always use immutable keys (like `String`, `UUID`, or Java `record`s with immutable fields).

## 5. Specialized sets and maps

### `HashSet` and `LinkedHashSet`

`HashSet<E>` is literally a thin wrapper around a `HashMap<E, Object>` where every value points to a single shared dummy constant `PRESENT`. `LinkedHashSet<E>` wraps `LinkedHashMap<E, Object>` and preserves insertion order using a doubly linked list threaded through the map's entries.

### `LinkedHashMap` and O(1) LRU caches

By default, `LinkedHashMap` iterates in insertion order. Pass `accessOrder = true` to its 3-argument constructor and every `get()`, `put()`, or `compute()` moves that entry to the tail (most recently used position).

Override `removeEldestEntry(Map.Entry<K, V> eldest)` to turn `LinkedHashMap` into a bounded `O(1)` LRU cache in 8 lines:

```java
class LruCache<K, V> extends LinkedHashMap<K, V> {
    private final int maxEntries;

    LruCache(int maxEntries) {
        super(maxEntries, 0.75f, true);
        this.maxEntries = maxEntries;
    }

    @Override
    protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
        return size() > maxEntries;
    }
}
```

### `EnumSet` and `EnumMap`

Whenever your elements or keys are `enum` constants, skip `HashSet` and `HashMap`:

- **`EnumSet`** stores membership as a bit vector (`RegularEnumSet` uses a single `long` bitmask for enums with up to 64 constants; `JumboEnumSet` uses a `long[]`). Operations like `contains`, `add`, and bulk set operations run in a few CPU instructions with almost zero memory overhead.
- **`EnumMap`** backs the map with a plain `Object[]` indexed by `key.ordinal()`. No hashing, no collisions, and natural enum declaration order for free.

### `IdentityHashMap` and `WeakHashMap`

Two niche maps worth recognizing:

- **`IdentityHashMap`** compares keys by reference equality (`==`) and `System.identityHashCode`, ignoring `equals`/`hashCode`. Useful for object graphs, serialization cycles, and proxy metadata.
- **`WeakHashMap`** wraps keys in `WeakReference`. Once no strong reference to a key exists outside the map, GC can reclaim it and the entry disappears on subsequent map operations. Do not confuse it with a general-purpose cache: if the value holds a strong reference back to the key, the key can never be collected.

## 6. Sorted structures and binary heaps

### `TreeMap` and `TreeSet` (`NavigableMap` / `NavigableSet`)

`TreeMap` is a Red-Black tree with `O(log n)` `get`, `put`, and `remove`. `TreeSet` wraps a `TreeMap`. Both reject `null` keys when using natural ordering (a custom `Comparator` can handle `null` explicitly with `Comparator.nullsFirst(...)`).

The real power of `TreeMap` and `TreeSet` is the `NavigableMap` and `NavigableSet` API for range and neighbor queries:

- `floorKey(k)` / `ceilingKey(k)`: greatest key `<= k` / least key `>= k`
- `lowerKey(k)` / `higherKey(k)`: strictly `< k` / strictly `> k`
- `subMap(from, fromInclusive, to, toInclusive)`: live range view in `O(log n)`

If you only need insertion order, use `LinkedHashMap` (`O(1)`). Use `TreeMap` when you actually need sorted traversal or range queries.

### `PriorityQueue`

`PriorityQueue` is an unbounded binary min-heap backed by a resizable `Object[]` array.

- `offer` / `poll`: `O(log n)`
- `peek`: `O(1)`
- Building a heap from an existing `Collection` via `new PriorityQueue<>(collection)`: `O(n)` using Floyd's bottom-up heapify, faster than `n` calls to `offer` (`O(n log n)`).

Three `PriorityQueue` pitfalls catch people regularly:

1. **Iterating a `PriorityQueue` does NOT visit elements in sorted order.** Its iterator walks the backing heap array directly. To drain in priority order, repeatedly call `poll()`.
2. **No `null` elements.**
3. **Mutating an element's priority field in place corrupts the heap.** `PriorityQueue` does not watch your objects for changes. To change priority, remove the element, update it, and re-offer it (or push a new immutable entry and ignore stale ones on `poll`).

## 7. `Comparable`, `Comparator`, and sorting

### `Comparable` vs `Comparator`

- `Comparable<T>` defines a type's single **natural ordering** via `compareTo(T other)`.
- `Comparator<T>` defines external, reusable orderings. Compose them with static helpers instead of hand-rolling subtraction:

```java
Comparator<Task> byPriorityThenName = Comparator
        .comparingInt(Task::priority)
        .thenComparing(Task::name, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
```

Never write `(a, b) -> a.id() - b.id()` for arbitrary `int` values. If `a.id()` is `Integer.MIN_VALUE` and `b.id()` is `1`, subtraction overflows and returns a positive number, breaking transitivity. Use `Integer.compare(a.id(), b.id())` or `Comparator.comparingInt(...)`.

### Consistency with `equals`

A `Comparable` or `Comparator` is **consistent with `equals`** when `a.compareTo(b) == 0` if and only if `a.equals(b)` is `true`.

`BigDecimal` famously violates this:

```java
var a = new BigDecimal("1.0");
var b = new BigDecimal("1.00");

a.equals(b);      // false (different scale: 1 vs 2)
a.compareTo(b);   // 0     (numerically equal)
```

Because `HashSet` relies on `equals`/`hashCode` while `TreeSet` relies on `compareTo`, adding `a` and `b` to a `HashSet` produces size `2`, while adding them to a `TreeSet` produces size `1`.

### Sorting algorithm: TimSort

`List.sort(comparator)` and `Collections.sort(list)` both use **TimSort**, a hybrid merge/insertion sort.

- **Stable:** equal elements keep their relative input order.
- **Adaptive:** runs in `O(n)` on already-sorted or nearly-sorted data, and `O(n log n)` worst case.
- **Strict contract enforcement:** TimSort actively checks that your `Comparator` obeys reflexivity, antisymmetry, and transitivity. If your comparator violates the contract (for example, returning `1` for both `(a, b)` and `(b, a)`, or overflowing subtraction), TimSort throws `IllegalArgumentException: Comparison method violates its general contract!`.

## 8. Unmodifiable views vs immutable collections

Java has three very different ways to make a collection read-only, and mixing them up causes bugs:

| Factory | Backed by original? | Allows `null`? | Structural mutation | Element mutation (`set`) |
| --- | --- | --- | --- | --- |
| `Arrays.asList(arr)` | Yes (the array) | Yes | Throws `UOE` | Allowed (mutates array!) |
| `Collections.unmodifiableList(list)` | Yes (live view) | Yes | Throws `UOE` | Throws `UOE` |
| `List.of(...)` / `List.copyOf(coll)` | No (independent) | No (throws `NPE`) | Throws `UOE` | Throws `UOE` |

(`UOE` = `UnsupportedOperationException`, `NPE` = `NullPointerException`.)

Two subtleties:

1. **`Collections.unmodifiableList(src)` is only a read-only wrapper.** If someone still holds a reference to `src` and calls `src.add("x")`, the unmodifiable view immediately reflects `"x"`. Use `List.copyOf(src)` when you want a defensive snapshot that cannot change behind your back.
2. **All three are shallow.** `List.of(mutableUser)` stops anyone from adding or removing list slots, but it does not stop `list.getFirst().setName("hacked")`. True deep immutability requires immutable elements (like `record`s).

`List.copyOf`, `Set.copyOf`, and `Map.copyOf` are also smart: if the input is already an unmodifiable collection created by `List.of`/`copyOf`, they return the same reference with zero copying.

## 9. Fail-fast iterators and concurrent collections

### How fail-fast works (`modCount`)

Non-concurrent collections like `ArrayList` and `HashMap` maintain an internal `int modCount` counter that increments on every structural modification (add, remove, clear, resize).

When you create an `Iterator`, it snapshots `int expectedModCount = modCount`. On every `next()` or `remove()`, the iterator checks `if (modCount != expectedModCount) throw new ConcurrentModificationException();`.

Two facts about `ConcurrentModificationException`:

1. **It happens in single-threaded code all the time**, usually from modifying a list inside a `for-each` loop.
2. **It is best-effort, not a concurrency guarantee.** Because `modCount` is a plain non-volatile `int`, mutating a `HashMap` from two threads simultaneously can silently corrupt the table or lose updates without ever throwing `CME`. Never catch `CME` for program logic, and never rely on fail-fast collections for thread safety.

### Concurrent collections overview

Synchronized wrappers (`Collections.synchronizedMap(new HashMap<>())`) lock the entire collection on every call. Even worse, iterating a synchronized wrapper still requires manual external `synchronized (map)` locking, and compound operations like check-then-act (`if (!map.containsKey(k)) map.put(k, v)`) still race.

Use `java.util.concurrent` collections instead (we will go deeper into their memory-model guarantees in Stage II, Lesson 11):

- **`ConcurrentHashMap<K, V>`:** Uses lock-free reads (volatile reads) and fine-grained CAS plus per-bucket locking on writes. Its iterators are **weakly consistent**: they never throw `ConcurrentModificationException`, reflect the state at or after iterator creation, and may or may not show concurrent updates. It rejects `null` keys and values (so `get(k) == null` unambiguously means absent, not mapped to `null`). Always use its atomic compound methods: `putIfAbsent`, `computeIfAbsent`, `compute`, and `merge`.
- **`CopyOnWriteArrayList<E>`:** Copies the entire backing array on every write (`add`, `set`, `remove`). Reads and iterations are completely lock-free and operate on an immutable snapshot. Great for tiny, rarely-mutated lists like event listener registries; terrible for write-heavy workloads.
- **`ConcurrentSkipListMap<K, V>` / `ConcurrentSkipListSet<E>`:** Concurrent, lock-free sorted `NavigableMap`/`NavigableSet` built on a skip list (`O(log n)` operations, weakly consistent iterators).

## 10. Complexity and memory tradeoffs

| Collection | Access / Lookup | Insert / Delete | Ordering | Nulls | Notes |
| --- | --- | --- | --- | --- | --- |
| `ArrayList` | `O(1)` by index | `O(1)` amort. end, `O(n)` middle | Insertion / index | Yes | Best default list; cache-friendly |
| `ArrayDeque` | `O(1)` ends | `O(1)` amort. ends | FIFO / LIFO | No | Best default queue and stack |
| `LinkedList` | `O(n)` by index | `O(1)` ends or with iterator | Insertion / index | Yes | High memory overhead, poor cache locality |
| `HashMap` / `HashSet` | `O(1)` avg, `O(log n)` worst* | `O(1)` avg | None | 1 null key (`HashMap`) | Treeifies at 8 collisions (cap >= 64) |
| `LinkedHashMap` / `Set` | `O(1)` avg | `O(1)` avg | Insertion or access | 1 null key | Use for deterministic order or LRU cache |
| `EnumSet` / `EnumMap` | `O(1)` | `O(1)` | Enum declaration | No | Bitmask / array backed; fastest for enums |
| `TreeMap` / `TreeSet` | `O(log n)` | `O(log n)` | Sorted | No (natural order) | Red-Black tree; supports range queries |
| `PriorityQueue` | `O(1)` peek | `O(log n)` offer/poll | Min-heap | No | Iteration is NOT sorted |
| `ConcurrentHashMap` | `O(1)` avg | `O(1)` avg | None | No | Weakly consistent iterators; atomic `compute`/`merge` |
| `CopyOnWriteArrayList` | `O(1)` by index | `O(n)` copy on write | Insertion / index | Yes | Snapshot iterators; read-mostly workloads |

*`O(log n)` worst-case bucket lookup in `HashMap` assumes keys are `Comparable` (or have distinct identity hash codes) and table capacity >= 64.

---

# Exercises

Work through these in `core/collections/`. Create a `src/` folder if you want to mirror earlier chapters, or place the files directly in `core/collections/` and compile/run with `javac` and `java`.

## Exercise 1: Sequenced collections and backed views

Create `ViewsLab.java`:

1. Create a mutable `ArrayList<String>` with `"a"`, `"b"`, `"c"`, `"d"`, `"e"`.
2. Call `var rev = list.reversed();` and `rev.addFirst("z");`. Print both `list` and `rev` to verify that `reversed()` is a live view and `addFirst` on the reversed view appended to the end of `list`.
3. Create `var sub = list.subList(1, 4);`, call `sub.clear();`, and print `list`.
4. Create a new `sub = list.subList(0, 2);`, then structurally modify the parent directly with `list.add("x");`. Now call `sub.size()` inside a `try / catch (ConcurrentModificationException e)` block and confirm the parent edit invalidated the view.
5. Try calling `addFirst("a")` on a `TreeSet<String>` inside a `try / catch (UnsupportedOperationException e)` block and confirm it compiles but throws at runtime.

**Done when:** you have seen bidirectional mutations through `reversed()` and `subList()`, caught `CME` on an invalidated `subList`, and confirmed `TreeSet.addFirst` throws `UnsupportedOperationException`.

## Exercise 2: `HashMap` mutable keys, treeification, and `LinkedHashMap` LRU

Create `HashingLab.java`:

1. **Mutable key trap:** Define a small mutable class `MutableKey` with a mutable `String id` field used in `equals` and `hashCode`. Put `k` into a `HashMap<MutableKey, String>`, mutate `k.id = "changed"`, then print `map.get(k)`, `map.containsKey(k)`, `map.size()`, and `map.entrySet()`. Observe the stranded entry.
2. **Collision stress / treeification:** Create a `Key` class whose `hashCode()` always returns `42` (forcing every key into bucket 42) and implements `Comparable<Key>`. Insert 20,000 keys into a `HashMap` and time 20,000 lookups. Then remove `implements Comparable<Key>` (or create a second non-comparable bad-hash key) and compare the lookup time.
3. **LRU cache:** Implement `LruCache<K, V> extends LinkedHashMap<K, V>` with capacity `3` using `accessOrder = true` and `removeEldestEntry`. Put `1`, `2`, `3`, call `get(1)` to refresh `1`, then put `4`. Verify that `2` was evicted and the iteration order is `[3, 1, 4]`.

**Done when:** you have reproduced a stranded mutable key, measured collision lookup performance, and verified LRU eviction order `[3, 1, 4]`.

## Exercise 3: `NavigableMap`, `PriorityQueue` pitfalls, and `Comparable` vs `equals`

Create `OrderingLab.java`:

1. **`BigDecimal` inconsistency:** Insert `new BigDecimal("1.0")` and `new BigDecimal("1.00")` into both a `HashSet<BigDecimal>` and a `TreeSet<BigDecimal>`. Print both sets and their sizes (`2` vs `1`).
2. **`NavigableMap` range query:** Populate a `TreeMap<Integer, String>` mapping timestamps (`100`, `200`, `350`, `500`, `700`) to event names. Use `floorEntry(360)`, `ceilingEntry(360)`, and `subMap(200, true, 500, false)` and print the results.
3. **`PriorityQueue` pitfalls:**
   - Insert `50, 10, 40, 20, 30` into a `PriorityQueue<Integer>`. Print the queue via a `for-each` loop (not sorted) and then drain it with `while (!pq.isEmpty()) pq.poll()` (sorted).
   - Create a `PriorityQueue` of mutable `Job(String name, int priority)` ordered by `priority`. Offer jobs with priorities `10`, `20`, `30`. Mutate the `30` job's priority to `1` in place, then drain the queue and observe that the heap invariant broke.

**Done when:** you have observed the `BigDecimal` `HashSet`/`TreeSet` divergence, queried ranges with `NavigableMap`, and seen both `PriorityQueue` traps firsthand.

## Exercise 4: Unmodifiable views vs immutable factories and fail-fast `modCount`

Create `MutabilityLab.java`:

1. Create a mutable `ArrayList<String> backing = new ArrayList<>(List.of("a", "b"));`.
   - Wrap it with `List<String> view = Collections.unmodifiableList(backing);`.
   - Snapshot it with `List<String> snap = List.copyOf(backing);`.
   - Append `"c"` to `backing` and print `view` (`[a, b, c]`) vs `snap` (`[a, b]`).
   - Verify `List.copyOf(snap) == snap` is `true` (identity check, no copy made).
2. Create `String[] arr = {"x", "y"};` and `List<String> wrapped = Arrays.asList(arr);`. Call `wrapped.set(0, "z")` and verify `arr[0]` changed to `"z"`, while `wrapped.add("w")` throws `UnsupportedOperationException`.
3. Trigger `ConcurrentModificationException` in a single thread by calling `list.remove(s)` inside a `for-each` loop over an `ArrayList`. Then fix it two ways: once with an explicit `Iterator.remove()`, and once with `list.removeIf(...)`.

**Done when:** you have contrasted live unmodifiable views, `Arrays.asList`, and `List.copyOf`, and reproduced and fixed single-threaded `CME`.

## Exercise 5: `ConcurrentHashMap` atomic updates and `CopyOnWriteArrayList`

Create `ConcurrentLab.java`:

1. **Word frequency counter under contention:** Spawn 8 threads (or use `ExecutorService`), each incrementing counts for the same 10 keys 10,000 times.
   - First do a broken non-atomic update on `ConcurrentHashMap`: `map.put(k, map.getOrDefault(k, 0) + 1);` and print the total sum across all keys (it will be less than `800_000` due to lost updates).
   - Next fix it with `map.merge(k, 1, Integer::sum);` and verify the total sum is exactly `800_000`.
2. **Weakly consistent vs snapshot iterators:**
   - Start iterating a `CopyOnWriteArrayList<String>` containing `"a"`, `"b"`, `"c"`. Inside the loop, call `list.add("d")`. Observe that the iterator never throws `CME` and does NOT see `"d"`, while printing `list` after the loop shows `["a", "b", "c", "d"]`.

**Done when:** you have seen lost updates with `get`+`put` on `ConcurrentHashMap`, fixed them with `merge`, and observed snapshot iteration on `CopyOnWriteArrayList`.

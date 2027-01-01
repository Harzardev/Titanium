package dev.titanium.far;

import dev.titanium.core.TitaniumCore;
import dev.titanium.mixin.far.MinecraftServerAccessor;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.List;
import java.util.Queue;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.LightLayer;
import org.lwjgl.system.MemoryUtil;

final class FarWorld implements FarGenerator.Changes {
   private static final int ROOT_SIZE = 3;
   private static final int GROUPS_PER_REACH = FarTerrain.LARGEST_REACH / FarGenerator.GROUP + 2;
   private static final int RECHECK = 8;
   private static final int FLOOR_CHUNKS = 6;
   private static final int EDGE_CHUNKS = 10;
   private static final int CAVES = 48;
   private static final int MOST_WAITING = 24;
   private static final long LIGHT_DELAY = 1000L;
   private static final long QUIET = 700L;
   private static final long SAVE_INTERVAL = 30000L;
   private static final int RECOGNIZING_CHUNKS = 24;
   private static final long RECOGNIZING_TIME = 2500L;
   private static final int UPLOAD_BYTES = 3 << 20;
   private static final long SETTLED = 2500L;
   private static final long LONGEST_WAIT = 15000L;
   private static final int[] SAMPLES = {0, 15, 136, 240, 255};
   private static final int[][] SPIRAL = spiral();
   final ClientLevel level;
   private final Path folder;
   private volatile FarStore store;
   final boolean floating;
   private final FarGenerator generator;
   private final List<FarThread> threads = new ArrayList<>();
   private final Queue<Capture> captures = new ConcurrentLinkedQueue<>();
   private final Queue<Capture> urgent = new ConcurrentLinkedQueue<>();
   private final Queue<Long> changes = new ConcurrentLinkedQueue<>();
   private final Queue<Mesh> finished = new ConcurrentLinkedQueue<>();
   private final ArrayDeque<Request> requests = new ArrayDeque<>();
   private final LongOpenHashSet doneGroups = new LongOpenHashSet();
   private final LongOpenHashSet busyGroups = new LongOpenHashSet();
   private final LongOpenHashSet shownGroups = new LongOpenHashSet();
   private final long opened = System.currentTimeMillis();
   private final LongOpenHashSet edited = new LongOpenHashSet();
   private final Long2ObjectOpenHashMap<Node> nodes = new Long2ObjectOpenHashMap<>();
   private final Long2ObjectOpenHashMap<Root> roots = new Long2ObjectOpenHashMap<>();
   private final List<Node> near = new ArrayList<>();
   private Root[] ordered = new Root[0];
   private int waiting;
   private int frame;
   private volatile int centerX = Integer.MIN_VALUE;
   private volatile int centerZ;
   private volatile int view;
   private volatile int reach;
   private volatile boolean pack;
   private volatile boolean closed;
   private volatile boolean calm;
   private volatile int round;
   private volatile int finishedRound = -1;
   private volatile long lastSave = System.currentTimeMillis();
   private int detail;
   private boolean full;

   static final class Root {
      private final int x;
      private final int z;
      Node[] drawn;
      private Node[] target;
      private int mark;
      private double distance;

      private Root(int x, int z) {
         this.x = x;
         this.z = z;
      }
   }

   private record Capture(LevelChunk chunk, long due) {
   }

   private record Request(Node node, int version) {
   }

   FarWorld(ClientLevel level) {
      this.level = level;
      this.folder = folder(level);
      this.store = Minecraft.getInstance().getSingleplayerServer() == null ? null : FarStores.open(this.folder, true);
      this.floating = level.dimension() == Level.END;
      this.generator = generator(level);
      int count = Math.clamp(Runtime.getRuntime().availableProcessors() / 4, 2, 3);
      for (int i = 0; i < count; i++) {
         boolean collects = i > 0;
         FarThread thread = new FarThread(() -> this.work(collects), i);
         this.threads.add(thread);
         thread.start();
      }
   }

   private static int[][] spiral() {
      List<int[]> list = new ArrayList<>();
      for (int z = -GROUPS_PER_REACH; z <= GROUPS_PER_REACH; z++) {
         for (int x = -GROUPS_PER_REACH; x <= GROUPS_PER_REACH; x++) {
            list.add(new int[]{x, z});
         }
      }
      list.sort(Comparator.comparingInt(offset -> offset[0] * offset[0] + offset[1] * offset[1]));
      return list.toArray(int[][]::new);
   }

   private static Path folder(ClientLevel level) {
      Minecraft minecraft = Minecraft.getInstance();
      IntegratedServer local = minecraft.getSingleplayerServer();
      ServerData server = minecraft.getCurrentServer();
      String name = local != null
         ? ((MinecraftServerAccessor) local).titanium$storage().getLevelId() + " " + Long.toHexString(local.overworld().getSeed()) : "server " + (server == null ? "" : server.ip);
      String place = level.dimension().identifier().toString();
      return FabricLoader.getInstance().getGameDir().resolve("titanium").resolve("far").resolve(clean(name)).resolve(clean(place));
   }

   private static String clean(String name) {
      return name.replaceAll("[^A-Za-z0-9._ -]", "_");
   }

   private static FarGenerator generator(ClientLevel level) {
      IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
      ServerLevel source = server == null ? null : server.getLevel(level.dimension());
      if (source == null) {
         return null;
      }
      try {
         return new FarGenerator(source);
      } catch (RuntimeException | LinkageError e) {
         TitaniumCore.LOGGER.warn("Far terrain only shows visited places in this world", e);
         return null;
      }
   }

   void loaded(LevelChunk chunk) {
      this.captures.add(new Capture(chunk, System.currentTimeMillis() + LIGHT_DELAY));
   }

   void edited(LevelChunk chunk) {
      this.edited.add(chunk.getPos().pack());
   }

   void dropped(LevelChunk chunk) {
      if (this.edited.remove(chunk.getPos().pack())) {
         this.urgent.add(new Capture(chunk, 0L));
      }
   }

   @Override
   public void changed(int x, int z) {
      this.changes.add(ChunkPos.pack(x, z));
   }

   private void work(boolean collects) {
      Scanner scanner = null;
      Mesher mesher = null;
      while (!this.closed) {
         try {
            if (scanner == null) {
               if (this.store == null && (collects || !this.recognize())) {
                  Thread.sleep(50L);
                  continue;
               }
               scanner = new Scanner(this.store.palette);
               mesher = new Mesher(this.store);
            }
            if (!this.step(scanner, mesher, collects)) {
               Thread.sleep(15L);
            }
         } catch (InterruptedException e) {
            break;
         } catch (RuntimeException | LinkageError e) {
            if (!this.closed) {
               TitaniumCore.LOGGER.warn("A far terrain step failed", e);
            }
         }
      }
   }

   private boolean recognize() {
      long now = System.currentTimeMillis();
      List<LevelChunk> chunks = new ArrayList<>();
      boolean late = false;
      for (Capture capture : this.captures) {
         if (capture.due > now || chunks.size() == RECOGNIZING_CHUNKS) {
            break;
         }
         late |= now - capture.due > RECOGNIZING_TIME;
         chunks.add(capture.chunk);
      }
      if (chunks.isEmpty() || chunks.size() < RECOGNIZING_CHUNKS && !late) {
         return false;
      }
      this.store = FarStores.recognize(this.folder, chunks);
      return true;
   }

   private boolean step(Scanner scanner, Mesher mesher, boolean collects) {
      Capture capture = this.urgent.poll();
      if (capture == null) {
         synchronized (this.captures) {
            capture = this.captures.peek();
            capture = capture != null && capture.due <= System.currentTimeMillis() ? this.captures.poll() : null;
         }
      }
      if (capture != null) {
         this.capture(capture.chunk, scanner);
         return true;
      }
      Request request;
      synchronized (this.requests) {
         request = this.requests.poll();
      }
      if (request != null) {
         Mesh mesh;
         try {
            mesh = mesher.build(request.node, request.version, this.pack, this.floating);
         } catch (RuntimeException e) {
            mesh = new Mesh(request.node, request.version, null, new int[Mesh.GROUPS], 0, 0, false);
            TitaniumCore.LOGGER.warn("Could not build a far terrain tile", e);
         }
         this.finished.add(mesh);
         return true;
      }
      if (!collects) {
         long now = System.currentTimeMillis();
         if (now - this.lastSave > SAVE_INTERVAL && this.centerX != Integer.MIN_VALUE) {
            this.lastSave = now;
            this.store.save(this.centerX, this.centerZ, FarTerrain.LARGEST_REACH + 16);
         }
         return false;
      }
      return this.collect(scanner);
   }

   private void capture(LevelChunk chunk, Scanner scanner) {
      ChunkPos pos = chunk.getPos();
      LayerLightEventListener lights = this.level.getLightEngine().getLayerListener(LightLayer.BLOCK);
      BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
      int minY = chunk.getMinY(), x = pos.getMinBlockX(), z = pos.getMinBlockZ();
      Source.Light light = (lx, ly, lz) -> lights.getLightValue(at.set(x + lx, minY + ly, z + lz));
      byte[] data = scanner.scan(new Source(chunk.getSections(), minY, x, z, light, this.floating));
      if (this.store.put(pos.x(), pos.z(), data, FarStore.REAL)) {
         this.changed(pos.x(), pos.z());
      }
   }

   private boolean collect(Scanner scanner) {
      int round = this.round;
      if (this.finishedRound == round || this.centerX == Integer.MIN_VALUE) {
         return false;
      }
      int centerX = this.centerX, centerZ = this.centerZ, view = this.view, reach = this.reach + 1, group = FarGenerator.GROUP;
      int baseX = Math.floorDiv(centerX, group), baseZ = Math.floorDiv(centerZ, group), x = 0, z = 0;
      boolean found = false, busy = false;
      synchronized (this.doneGroups) {
         for (int[] offset : SPIRAL) {
            x = baseX + offset[0];
            z = baseZ + offset[1];
            int nearX = Math.max(0, Math.max(x * group - centerX, centerX - x * group - group + 1));
            int nearZ = Math.max(0, Math.max(z * group - centerZ, centerZ - z * group - group + 1));
            if (nearX * nearX + nearZ * nearZ > reach * reach) {
               continue;
            }
            int farX = Math.max(Math.abs(x * group - centerX), Math.abs(x * group + group - 1 - centerX));
            int farZ = Math.max(Math.abs(z * group - centerZ), Math.abs(z * group + group - 1 - centerZ));
            if (this.generator != null && farX * farX + farZ * farZ < view * view && this.store.isLoaded(x * group, z * group)) {
               continue;
            }
            long key = ChunkPos.pack(x, z);
            if (this.busyGroups.contains(key)) {
               busy = true;
               continue;
            }
            if (this.doneGroups.contains(key)) {
               if (this.store.isLoaded(x * group, z * group)) {
                  continue;
               }
               this.shownGroups.remove(key);
            }
            this.busyGroups.add(key);
            found = true;
            break;
         }
      }
      if (!found) {
         if (!busy) {
            this.finishedRound = round;
         }
         return false;
      }
      boolean calm = this.calm;
      try {
         this.fill(x, z, scanner, calm);
      } finally {
         synchronized (this.doneGroups) {
            this.busyGroups.remove(ChunkPos.pack(x, z));
            if (calm == this.calm) {
               this.doneGroups.add(ChunkPos.pack(x, z));
            }
         }
      }
      return true;
   }

   private void fill(int groupX, int groupZ, Scanner scanner, boolean calm) {
      int group = FarGenerator.GROUP;
      this.store.load(groupX * group, groupZ * group);
      boolean shows;
      synchronized (this.doneGroups) {
         shows = this.shownGroups.add(ChunkPos.pack(groupX, groupZ));
      }
      for (int i = 0; shows && i < group * group; i++) {
         int x = groupX * group + i % group, z = groupZ * group + i / group;
         if (this.store.get(x, z) != null) {
            this.changed(x, z);
         }
      }
      if (calm && this.generator != null && this.generator.isWorking() && !this.closed) {
         this.generator.fill(groupX, groupZ, this.store, scanner, this);
      }
   }

   private void calmDown() {
      long waited = System.currentTimeMillis() - this.opened;
      if (waited > LONGEST_WAIT || waited > SETTLED && Minecraft.getInstance().levelRenderer.hasRenderedAllSections()) {
         synchronized (this.doneGroups) {
            this.calm = true;
            this.doneGroups.clear();
         }
         this.round++;
      }
   }

   void update(double cameraX, double cameraZ, ViewArea area, int reach, int detail, boolean pack, QuadBuffer buffer) {
      this.frame++;
      if (!this.calm) {
         this.calmDown();
      }
      int x = SectionPos.blockToSectionCoord(cameraX), z = SectionPos.blockToSectionCoord(cameraZ), view = area.getViewDistance();
      boolean switched = pack != this.pack;
      if (switched) {
         this.pack = pack;
         this.rebuild();
      }
      if (this.centerX == Integer.MIN_VALUE) {
         for (int dz = -view - 2; dz <= view + 2; dz++) {
            for (int dx = -view - 2; dx <= view + 2; dx++) {
               LevelChunk chunk = this.level.getChunkSource().getChunk(x + dx, z + dz, ChunkStatus.FULL, false);
               if (chunk != null) {
                  this.loaded(chunk);
               }
            }
         }
      }
      if (switched || x != this.centerX || z != this.centerZ || view != this.view || reach != this.reach || detail != this.detail) {
         this.centerX = x;
         this.centerZ = z;
         this.view = view;
         this.reach = reach;
         this.detail = detail;
         this.round++;
         this.retarget(buffer);
      }
      this.applyChanges();
      this.upload(buffer);
      this.cover(area);
      this.settle(buffer);
      this.request();
   }

   void rebuild() {
      long now = System.currentTimeMillis();
      for (Node node : this.nodes.values()) {
         node.version++;
         node.changedAt = now - QUIET;
      }
   }

   private void applyChanges() {
      long now = System.currentTimeMillis();
      for (int i = 0; i < 4096; i++) {
         Long change = this.changes.poll();
         if (change == null) {
            return;
         }
         int x = ChunkPos.getX(change), z = ChunkPos.getZ(change);
         this.touch(x, z, now);
         this.touch(x - 1, z, now);
         this.touch(x + 1, z, now);
         this.touch(x, z - 1, now);
         this.touch(x, z + 1, now);
      }
   }

   private void touch(int x, int z, long now) {
      for (int size = 0; size <= ROOT_SIZE; size++) {
         int nodeX = x >> size << size, nodeZ = z >> size << size;
         for (int level = 0; level < FarTerrain.LEVELS; level++) {
            for (int floor = 0; floor < 2; floor++) {
               Node node = this.nodes.get(Node.key(nodeX, nodeZ, size, level, floor == 1));
               if (node == null) {
                  continue;
               }
               if (node.version == node.requested || node.requested < 0) {
                  node.changedAt = now;
               }
               node.version++;
            }
         }
      }
   }

   private void retarget(QuadBuffer buffer) {
      int span = 1 << ROOT_SIZE, radius = (this.reach >> ROOT_SIZE) + 1, rootX = this.centerX >> ROOT_SIZE, rootZ = this.centerZ >> ROOT_SIZE;
      List<Root> list = new ArrayList<>();
      List<Node> target = new ArrayList<>();
      this.near.clear();
      for (int z = rootZ - radius; z <= rootZ + radius; z++) {
         for (int x = rootX - radius; x <= rootX + radius; x++) {
            target.clear();
            this.split(x * span, z * span, ROOT_SIZE, target);
            if (target.isEmpty()) {
               continue;
            }
            long key = ChunkPos.pack(x, z);
            Root root = this.roots.get(key);
            if (root == null) {
               root = new Root(x, z);
               this.roots.put(key, root);
            }
            root.mark = this.frame;
            root.target = target.toArray(Node[]::new);
            if (root.drawn == null) {
               root.drawn = root.target;
            }
            double dx = (x + 0.5) * span - this.centerX, dz = (z + 0.5) * span - this.centerZ;
            root.distance = dx * dx + dz * dz;
            list.add(root);
         }
      }
      this.roots.values().removeIf(root -> root.mark != this.frame);
      list.sort(Comparator.comparingDouble(root -> root.distance));
      this.ordered = list.toArray(Root[]::new);
      this.sweep(buffer);
   }

   private int distance(int from, int length, int center) {
      return Math.max(0, Math.max(from - center, center - from - length + 1));
   }

   private void split(int x, int z, int size, List<Node> target) {
      int length = 1 << size, dx = this.distance(x, length, this.centerX), dz = this.distance(z, length, this.centerZ), squared = dx * dx + dz * dz;
      if (squared > this.reach * this.reach) {
         return;
      }
      int close = this.view + 2;
      if (size > 0 && squared <= close * close) {
         int half = length / 2;
         this.split(x, z, size - 1, target);
         this.split(x + half, z, size - 1, target);
         this.split(x, z + half, size - 1, target);
         this.split(x + half, z + half, size - 1, target);
         return;
      }
      int level = FarTerrain.level(Math.sqrt(squared) * 16.0, this.detail);
      int seen = this.view + FLOOR_CHUNKS;
      boolean floor = this.pack || squared <= seen * seen;
      long key = Node.key(x, z, size, level, floor);
      Node node = this.nodes.get(key);
      if (node == null) {
         node = new Node(x, z, size, level, floor);
         this.nodes.put(key, node);
      }
      int rim = seen + EDGE_CHUNKS;
      node.edge = floor || squared <= rim * rim;
      target.add(node);
      if (size == 0) {
         this.near.add(node);
      }
   }

   private void sweep(QuadBuffer buffer) {
      for (Root root : this.ordered) {
         for (Node node : root.target) {
            node.mark = this.frame;
         }
         for (Node node : root.drawn) {
            node.mark = this.frame;
         }
      }
      this.nodes.values().removeIf(node -> {
         if (node.mark == this.frame) {
            return false;
         }
         node.dropped = true;
         this.release(node, buffer);
         return true;
      });
   }

   private void release(Node node, QuadBuffer buffer) {
      if (node.offset >= 0) {
         buffer.free(node.offset, node.quads);
      }
      node.offset = -1;
      node.quads = 0;
   }

   private void upload(QuadBuffer buffer) {
      int bytes = 0;
      while (bytes < UPLOAD_BYTES) {
         Mesh mesh = this.finished.poll();
         if (mesh == null) {
            return;
         }
         this.waiting--;
         Node node = mesh.node();
         try {
            if (node.dropped || mesh.version() < node.built) {
               continue;
            }
            this.release(node, buffer);
            node.built = mesh.version();
            node.ends = mesh.ends();
            node.bottom = mesh.bottom();
            node.top = mesh.top();
            if (mesh.data() != null) {
               bytes += mesh.data().remaining();
               int offset = buffer.upload(mesh.data());
               if (offset < 0) {
                  if (!this.full) {
                     this.full = true;
                     TitaniumCore.LOGGER.warn("The far terrain storage on the graphics card is full");
                  }
                  continue;
               }
               node.offset = offset;
               node.quads = mesh.quads();
            }
         } finally {
            if (mesh.data() != null) {
               MemoryUtil.memFree(mesh.data());
            }
         }
      }
   }

   private void cover(ViewArea area) {
      SectionPos center = area.getCameraSectionPos();
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      for (int i = 0, size = this.near.size(); i < size; i++) {
         Node node = this.near.get(i);
         if (!ChunkTrackingView.isInViewDistance(center.x(), center.z(), this.view, node.x, node.z)) {
            node.covered = false;
            node.afloat = false;
         } else if (!node.covered && !node.afloat || (this.frame + i) % RECHECK == 0) {
            this.check(node, area, center.y() - this.view, pos);
         }
      }
   }

   private void check(Node node, ViewArea area, int lowest, BlockPos.MutableBlockPos pos) {
      node.covered = false;
      node.afloat = false;
      LevelChunk chunk = this.level.getChunkSource().getChunk(node.x, node.z, ChunkStatus.FULL, false);
      if (chunk == null) {
         return;
      }
      int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
      int step = lowest > chunk.getMinY() >> 4 ? 1 : 5;
      for (int z = 0; z < 16; z += step) {
         for (int x = 0; x < 16; x += step) {
            int height = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            low = Math.min(low, height);
            high = Math.max(high, height);
         }
      }
      low = Math.max(low, chunk.getMinY());
      if (step == 1 && low < lowest << 4) {
         return;
      }
      boolean shallow = step == 1 && low - CAVES < lowest << 4;
      for (int y = low >> 4; y <= high >> 4; y++) {
         SectionRenderDispatcher.RenderSection section = area.getRenderSectionAt(pos.set(node.x << 4, y << 4, node.z << 4));
         if (section != null && section.getSectionMesh() == CompiledSectionMesh.UNCOMPILED) {
            return;
         }
      }
      node.afloat = shallow || this.hasOpenFloor(chunk, area, lowest, pos);
      node.covered = !node.afloat;
   }

   private boolean hasOpenFloor(LevelChunk chunk, ViewArea area, int lowest, BlockPos.MutableBlockPos pos) {
      for (int sample : SAMPLES) {
         int x = chunk.getPos().getMinBlockX() + (sample & 15), z = chunk.getPos().getMinBlockZ() + (sample >> 4);
         int surface = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, sample & 15, sample >> 4), y = surface;
         while (y >= chunk.getMinY() && !chunk.getFluidState(pos.set(x, y, z)).isEmpty()) {
            y--;
         }
         if (y >> 4 == surface >> 4 || y < chunk.getMinY()) {
            continue;
         }
         SectionRenderDispatcher.RenderSection section = area.getRenderSectionAt(pos.set(x, y, z));
         if (y >> 4 < lowest || section != null && section.getSectionMesh() == CompiledSectionMesh.UNCOMPILED) {
            return true;
         }
      }
      return false;
   }

   private void settle(QuadBuffer buffer) {
      boolean swapped = false;
      for (Root root : this.ordered) {
         if (root.drawn == root.target) {
            continue;
         }
         boolean ready = true;
         for (Node node : root.target) {
            if (!node.isSettled()) {
               ready = false;
               break;
            }
         }
         if (ready) {
            root.drawn = root.target;
            swapped = true;
         }
      }
      if (swapped) {
         this.sweep(buffer);
      }
   }

   private void request() {
      if (this.waiting >= MOST_WAITING) {
         return;
      }
      long now = System.currentTimeMillis();
      for (Root root : this.ordered) {
         for (Node node : root.target) {
            if (node.version == node.requested || node.covered && !this.isNearEdge(node)) {
               continue;
            }
            if (node.requested >= 0 && now - node.changedAt < QUIET) {
               continue;
            }
            node.requested = node.version;
            synchronized (this.requests) {
               this.requests.add(new Request(node, node.version));
            }
            if (++this.waiting >= MOST_WAITING) {
               return;
            }
         }
      }
   }

   private boolean isNearEdge(Node node) {
      int dx = node.x - this.centerX, dz = node.z - this.centerZ, inner = Math.max(0, this.view - 3);
      return dx * dx + dz * dz >= inner * inner;
   }

   Root[] ordered() {
      return this.ordered;
   }

   String progress() {
      if (this.generator == null) {
         return "places you have seen on this server";
      }
      int all = 0, done = 0, group = FarGenerator.GROUP, baseX = Math.floorDiv(this.centerX, group), baseZ = Math.floorDiv(this.centerZ, group), reach = this.reach;
      synchronized (this.doneGroups) {
         for (int[] offset : SPIRAL) {
            int distance = offset[0] * offset[0] + offset[1] * offset[1];
            if (distance * group * group <= reach * reach && distance * group * group > this.view * this.view) {
               all++;
               done += this.doneGroups.contains(ChunkPos.pack(baseX + offset[0], baseZ + offset[1])) ? 1 : 0;
            }
         }
      }
      return all == 0 ? "ready" : "land prepared " + done * 100 / all + "%";
   }

   void close(QuadBuffer buffer) {
      this.closed = true;
      for (Node node : this.nodes.values()) {
         node.dropped = true;
         this.release(node, buffer);
      }
      this.nodes.clear();
      this.roots.clear();
      this.ordered = new Root[0];
      Thread saver = new Thread(() -> {
         for (FarThread thread : this.threads) {
            try {
               thread.join(5000L);
            } catch (InterruptedException e) {
               return;
            }
         }
         Mesh mesh;
         while ((mesh = this.finished.poll()) != null) {
            if (mesh.data() != null) {
               MemoryUtil.memFree(mesh.data());
            }
         }
         if (this.store != null) {
            this.store.save(0, 0, Integer.MAX_VALUE / 2);
         }
      }, "Titanium far terrain saver");
      saver.setDaemon(true);
      saver.start();
   }
}

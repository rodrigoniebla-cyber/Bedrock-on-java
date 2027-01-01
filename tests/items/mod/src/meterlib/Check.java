package meterlib;
import java.util.*; import net.minecraft.client.*; import net.minecraft.client.player.LocalPlayer; import net.minecraft.core.*; import net.minecraft.core.component.DataComponents; import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity; import net.minecraft.world.item.*; import net.minecraft.world.level.block.state.BlockState; import net.minecraft.world.phys.Vec3;
/** Does what the test pack on the server asks for in chat, and prints what the game shows. */
public class Check {
 static final ArrayDeque<String> queue = new ArrayDeque<>(); static String[] job; static int t; static java.lang.reflect.Method use;
 static Minecraft mc() { return Minecraft.getInstance(); }
 public static void message(String s) { queue.add(s); }
 static String esc(String s) { return s.replace("\\", "").replace("\"", "'").replace("\n", " "); }
 static String item(ItemStack s) {
  if (s.isEmpty()) return "{\"id\":\"air\"}";
  StringBuilder b = new StringBuilder("{\"id\":\"" + BuiltInRegistries.ITEM.getKey(s.getItem()).getPath() + "\",\"n\":" + s.getCount() + ",\"max\":" + s.getMaxStackSize() + ",\"name\":\"" + esc(s.getHoverName().getString()) + "\"");
  if (s.isDamageableItem()) b.append(",\"dmg\":" + s.getDamageValue() + ",\"dur\":" + s.getMaxDamage());
  var f = s.get(DataComponents.FOOD); if (f != null) b.append(",\"food\":" + f.nutrition() + ",\"sat\":" + f.saturation() + ",\"always\":" + f.canAlwaysEat());
  var c = s.get(DataComponents.POTION_CONTENTS); if (c != null) b.append(",\"potion\":\"" + esc(c.potion().map(h -> h.getRegisteredName()).orElse("-")) + "\"");
  if (s.get(DataComponents.LORE) != null && !s.get(DataComponents.LORE).lines().isEmpty()) b.append(",\"lore\":\"" + esc(s.get(DataComponents.LORE).lines().get(0).getString()) + "\"");
  var e = s.get(DataComponents.STORED_ENCHANTMENTS); if (e != null && !e.isEmpty()) b.append(",\"ench\":\"" + esc(e.toString()) + "\"");
  var w = s.get(DataComponents.SUSPICIOUS_STEW_EFFECTS); if (w != null) b.append(",\"stew\":\"" + esc(w.toString()) + "\""); var o = s.get(DataComponents.INSTRUMENT); if (o != null) b.append(",\"horn\":\"" + esc(o.toString()) + "\"");
  var h = s.get(DataComponents.OMINOUS_BOTTLE_AMPLIFIER); if (h != null) b.append(",\"omen\":\"" + esc(h.toString()) + "\""); var x = s.get(DataComponents.FIREWORK_EXPLOSION); if (x != null) b.append(",\"star\":\"" + esc(x.toString()) + "\"");
  return b.append("}").toString(); }
 static String block(BlockPos p) { return mc().level.getBlockState(p).toString().replace("Block{minecraft:", "").replace("}", ""); }
 static java.util.List<ItemStack> tab; static int tabFrom;
 static Vec3 top(BlockPos b) { var h = mc().level.getBlockState(b).getShape(mc().level, b); if (h.isEmpty()) return new Vec3(b.getX() + .5, b.getY() + 1, b.getZ() + .5); var c = h.bounds(); return new Vec3(b.getX() + (c.minX + c.maxX) / 2, b.getY() + c.maxY - .02, b.getZ() + (c.maxY > .99 ? .5 : (c.minZ + c.maxZ) / 2)); }
 static String extra(Entity e) { if (e instanceof net.minecraft.world.entity.animal.sheep.Sheep h) return ":" + h.getColor() + (h.isSheared() ? "/sheared" : ""); if (e instanceof net.minecraft.world.entity.LivingEntity l && !(e instanceof net.minecraft.world.entity.animal.fish.TropicalFish)) { String b = BuiltInRegistries.ITEM.getKey(l.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.BODY).getItem()).getPath(), d = BuiltInRegistries.ITEM.getKey(l.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.SADDLE).getItem()).getPath(); return (b.equals("air") ? "" : ":" + b) + (d.equals("air") ? "" : ":" + d); } if (e instanceof net.minecraft.world.entity.decoration.Cushion c) return ":" + c.getColor(); if (e instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile t) return ":" + BuiltInRegistries.ITEM.getKey(t.getItem().getItem()).getPath(); return e instanceof net.minecraft.world.entity.animal.fish.TropicalFish f ? ":" + f.getPattern() + "/" + f.getBaseColor() + "/" + f.getPatternColor() : ""; }
 static void look(LocalPlayer p, Vec3 at) { Vec3 d = at.subtract(p.getEyePosition()); p.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z))); p.setXRot((float) Math.toDegrees(-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)))); }
 static List<Item> all; static { all = new ArrayList<>(); for (Item i : BuiltInRegistries.ITEM) all.add(i); }
 static void bad(String kind) throws Exception {
  var con = mc().getConnection(); var f = net.minecraft.network.Connection.class.getDeclaredField("channel"); f.setAccessible(true); var ch = (io.netty.channel.Channel) f.get(con.getConnection()); var pl = ch.pipeline();
  System.out.println("C|bad|" + kind + "|" + pl.names());
  if (kind.equals("apply")) { con.onPacketError(new net.minecraft.network.protocol.game.ClientboundSetHealthPacket(20, 20, 5), new IllegalStateException("made up")); return; }
  ch.eventLoop().execute(() -> { var b = io.netty.buffer.Unpooled.buffer(); var names = pl.names(); int via = names.indexOf("via-decoder");
   switch (kind) {
    case "translate" -> { b.writeByte(13); b.writeByte(1); pl.context(names.get(via - 1)).fireChannelRead(b); }
    case "read" -> { b.writeByte(1); b.writeByte(5); pl.context("via-decoder").fireChannelRead(b); }
    case "send" -> { b.writeByte(8); b.writeByte(-1); pl.context("encoder").writeAndFlush(b, ch.voidPromise()); } } });
 }
 static int bites; static Object bitingKey; static boolean was;
 public static void tick() throws Exception {
  if (mc().player != null && mc().player.fishing != null) { double dy = mc().player.fishing.getDeltaMovement().y; if (dy < -.2 && mc().player.fishing.isInWater()) { if (!was) { bites++; System.out.println("C|bite|" + dy); } was = true; } else was = false; }
  LocalPlayer p = mc().player; if (p == null || mc().level == null) return;
  if (job == null) { if (queue.isEmpty()) return; job = queue.poll().split("\\|"); t = 0; }
  switch (job[1]) {
   case "java" -> { for (Item i : all) { ItemStack s = new ItemStack(i); System.out.println("C|java|" + item(s) + "|" + (i instanceof BlockItem b ? BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath() : "")); } job = null; }
   case "st" -> { var q = p.getMainHandItem().get(DataComponents.CHARGED_PROJECTILES); String hk = ""; for (Entity e : mc().level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.projectile.FishingHook f) hk += " bobber(owner=" + (f.getPlayerOwner() == null ? "none" : f.getPlayerOwner().getName().getString()) + ",biting=" + bites + ",y=" + String.format("%.2f", f.getY()) + ",hooked=" + (f.getHookedIn() == null ? "-" : f.getHookedIn().getType().toShortString()) + ")";
     System.out.println("C|st|" + job[2] + "|" + item(p.getMainHandItem()) + "|loaded=" + (q != null && !q.isEmpty()) + "|using=" + p.isUsingItem() + "|fishing=" + (p.fishing != null) + hk); job = null; }
   case "key" -> { if (use == null) { use = Minecraft.class.getDeclaredMethod("startUseItem"); use.setAccessible(true); } if (job[2].equals("tap")) { use.invoke(mc()); job = null; return; } boolean dn = job[2].equals("1"); mc().options.keyUse.setDown(dn); if (dn) use.invoke(mc()); job = null; }
   case "bad" -> { bad(job[2]); job = null; }
   case "read" -> { for (int i = 0; i < 36; i++) System.out.println("C|read|" + job[2] + "|" + i + "|" + item(p.getInventory().getItem(i))); job = null; }
   case "use" -> { // IT|use|n|id|x|y|z|aim|hold
    int hold = Integer.parseInt(job[8]); BlockPos b = new BlockPos(Integer.parseInt(job[4]), Integer.parseInt(job[5]), Integer.parseInt(job[6])); boolean air = job[7].equals("air");
    if (t == 0) { p.getInventory().setSelectedSlot(0); if (mc().gui.screen() != null) p.closeContainer(); }
    if (t <= 2) { if (air) { p.setXRot(-25); p.setYRot(0); } else if (job[7].equals("mob")) { for (Entity e : mc().level.entitiesForRendering()) if (e != p && e instanceof net.minecraft.world.entity.LivingEntity && e.distanceTo(p) < 6) { look(p, e.getBoundingBox().getCenter()); break; } } else if (job[7].equals("under")) look(p, new Vec3(b.getX() + .5, b.getY(), b.getZ() + .5)); else look(p, job[7].equals("side") ? new Vec3(b.getX() + .5, b.getY() + .5, b.getZ()) : top(b)); }
    if (t == 3) { System.out.println("C|before|" + job[2] + "|" + job[3] + "|" + item(p.getMainHandItem()) + "|" + (mc().hitResult == null ? "" : mc().hitResult.getType()));
     if (use == null) { use = Minecraft.class.getDeclaredMethod("startUseItem"); use.setAccessible(true); }
     if (hold > 0) mc().options.keyUse.setDown(true); use.invoke(mc()); }
    if (t == 5) System.out.println("C|using|" + job[2] + "|" + job[3] + "|" + p.isUsingItem() + "|" + (mc().gui.screen() == null ? "" : mc().gui.screen().getClass().getSimpleName()));
    if (hold > 0 && t == 3 + hold) mc().options.keyUse.setDown(false);
    if (t >= 3 + hold + 9) {
     Set<String> es = new TreeSet<>(); for (Entity e : mc().level.entitiesForRendering()) if (e != p && Math.abs(e.getX() - b.getX()) < 25) es.add((job[7].equals("mob") && e instanceof net.minecraft.world.entity.LivingEntity) || BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals("tropical_fish") || e instanceof net.minecraft.world.entity.decoration.Cushion || e instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile ? BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath() + extra(e) : BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath());
     System.out.println("C|after|" + job[2] + "|" + job[3] + "|" + item(p.getInventory().getItem(0)) + "|" + item(p.getInventory().getItem(1)) + "|" + block(b) + "|" + (job[7].equals("under") ? block(b.below()) + "|" + block(b.below(2)) : block(b.above()) + "|" + block(b.above(2))) + "|" + block(b.north()) + "|" + String.join(",", es) + "|" + p.getFoodData().getFoodLevel() + "/" + p.getFoodData().getSaturationLevel() + "|" + item(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD)) + item(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)) + item(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS)) + item(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET)));
     if (mc().gui.screen() != null) { p.closeContainer(); mc().gui.setScreen(null); } job = null; } }
   case "tab" -> { if (tab == null) { net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(mc().level.enabledFeatures(), true, mc().level.registryAccess()); tab = new java.util.ArrayList<>(); for (var g : BuiltInRegistries.CREATIVE_MODE_TAB) for (ItemStack q : g.getSearchTabDisplayItems()) { ItemStack q1 = q.copy(); q1.setCount(1); if (!q.getComponentsPatch().isEmpty() && tab.stream().noneMatch(o -> ItemStack.isSameItemSameComponents(o, q1))) tab.add(q1); } System.out.println("C|tabsize|" + tab.size()); }
     int from = Integer.parseInt(job[2]); for (int i = 0; i < 9 && from + i < tab.size(); i++) { ItemStack s = tab.get(from + i); p.getInventory().setItem(i, s.copy()); mc().gameMode.handleCreativeModeItemAdd(s.copy(), 36 + i); System.out.println("C|tab|" + (from + i) + "|" + item(s)); } tabFrom = from; job = null; }
   case "tabr" -> { for (int i = 0; i < 9 && tabFrom + i < tab.size(); i++) System.out.println("C|tabr|" + (tabFrom + i) + "|" + item(p.getInventory().getItem(i))); job = null; }
   case "creative" -> { int from = Integer.parseInt(job[2]); for (int i = 0; i < 9 && from + i < all.size(); i++) { ItemStack s = new ItemStack(all.get(from + i)); p.getInventory().setItem(i, s.copy()); mc().gameMode.handleCreativeModeItemAdd(s, 36 + i); System.out.println("C|creative|" + (from + i) + "|" + BuiltInRegistries.ITEM.getKey(all.get(from + i)).getPath()); } job = null; }
   case "count" -> { p.connection.sendCommand("x"); job = null; }
   default -> job = null; }
  t++; } }

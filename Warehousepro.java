package warehousepro;
import java.util.*;
import java.time.LocalDateTime;
public class WarehouseApp {
 private static Scanner sc = new Scanner(System.in);
 private static Map<Integer, Item> items = new HashMap<>();
 private static Map<Integer, Location> locations = new HashMap<>();
 private static Map<String, InventoryRecord> inventory = new HashMap<>(); // key = itemId:locId
 private static Map<Integer, PickList> pickLists = new HashMap<>();
 private static Map<Integer, Pack> packs = new HashMap<>();
 private static Map<Integer, Shipment> shipments = new HashMap<>();
 private static int itemIdSeq = 1;
 private static int locationIdSeq = 1;
 private static int pickListSeq = 1;
 private static int packSeq = 1;
 private static int shipmentSeq = 1;
 public static void main(String[] args) {
 System.out.println("=== Warehouse Picking, Packing & Shipping System ===");
 boolean running = true;
 while (running) {
 printMenu();
 String choice = input("Choose option: ");
 switch (choice) {
 case "1": addItem(); break;
 case "2": addLocation(); break;
 case "3": adjustInventory(); break;
 case "4": createPickList(); break;
 case "5": recordPick(); break;
 case "6": createPack(); break;
 case "7": shipOrder(); break;
 case "8": inventorySummary(); break;
 case "9": showAllPickPackSummaries(); break;
 case "0": running = false; break;
     default: System.out.println("Invalid option."); break;
 }
 }
 System.out.println("Exiting. Goodbye!");
 }
 private static void printMenu() {
 System.out.println("\nMenu:");
 System.out.println("1. Add Item");
 System.out.println("2. Add Location");
 System.out.println("3. Adjust Inventory");
 System.out.println("4. Create Pick List");
 System.out.println("5. Record Pick");
 System.out.println("6. Create Pack");
 System.out.println("7. Ship Order");
 System.out.println("8. Inventory Summary");
 System.out.println("9. Show Pick/Pack Summaries");
 System.out.println("0. Exit");
 }
 private static void addItem() {
 String name = input("Item name: ").trim();
 if (name.isEmpty()) { System.out.println("Name required."); return; }
 Item it = new Item(itemIdSeq++, name);
 items.put(it.getId(), it);
 System.out.println("Added: " + it);
 }
 private static void addLocation() {
 String code = input("Location code (e.g. A1): ").trim();
 if (code.isEmpty()) { System.out.println("Code required."); return; }
 Location loc = new Location(locationIdSeq++, code);
 locations.put(loc.getId(), loc);
 System.out.println("Added: " + loc);
 }
 private static void adjustInventory() {
 if (items.isEmpty() || locations.isEmpty()) {
   System.out.println("Add at least one item and one location first.");
 return;
 }
 int itemId = readInt("Item ID: ", items.keySet());
 int locId = readInt("Location ID: ", locations.keySet());
 int qty = readIntNonNeg("Quantity (positive to increase, negative to decrease): ");
 String key = makeKey(itemId, locId);
 InventoryRecord rec = inventory.getOrDefault(key, new InventoryRecord(items.get(itemId), locations.get(locId), 
0));
 int newOnHand = rec.getOnHand() + qty;
 if (newOnHand < 0) {
 System.out.println("Cannot reduce below zero. Current on-hand: " + rec.getOnHand());
 return;
 }
 rec.setOnHand(newOnHand);
 inventory.put(key, rec);
 System.out.println("Inventory adjusted. " + rec);
 }
 private static void createPickList() {
 if (items.isEmpty()) { System.out.println("No items added."); return; }
 System.out.println("Create PickList. Enter line items (enter blank item ID to finish).");
 PickList pl = new PickList(pickListSeq++);
 while (true) {
 String s = input("Item ID (blank to finish): ").trim();
 if (s.isEmpty()) break;
 int itemId;
 try { itemId = Integer.parseInt(s); }
 catch (NumberFormatException e) { System.out.println("Invalid item ID"); continue; }
 if (!items.containsKey(itemId)) { System.out.println("Unknown item"); continue; }
 int qty = readIntNonNeg("Quantity to pick: ");
 if (qty == 0) { System.out.println("Quantity must be >0"); continue; 
 int available = totalAvailableForItem(itemId);
 if (available < qty) {
 System.out.println("Insufficient total inventory for item " + itemId + ". Available: " + available);
   continue;
 }
 int needed = qty;
 List<Location> sortedLocs = new ArrayList<>(locations.values());
 sortedLocs.sort(Comparator.comparingInt(Location::getId));
 for (Location loc : sortedLocs) {
 String key = makeKey(itemId, loc.getId());
 InventoryRecord rec = inventory.get(key);
 int av = (rec == null) ? 0 : rec.getOnHand();
 if (av <= 0) continue;
 int take = Math.min(av, needed);
 if (take > 0) {
 PickTask pt = new PickTask(items.get(itemId), loc, take);
 pl.addTask(pt);
 needed -= take;
 }
 if (needed == 0) break;
 }
 if (needed > 0) {
 System.out.println("Allocation failed for item " + itemId + ". Leftover: " + needed);
 } else {
 System.out.println("Added pick tasks for item " + itemId + " (total " + qty + ")");
 }
 }
 if (pl.getTasks().isEmpty()) {
 System.out.println("No tasks added. PickList discarded.");
 return;
 }
 pickLists.put(pl.getId(), pl);
 System.out.println("Created PickList ID " + pl.getId());
 System.out.println(pl.summary());
 }
 private static void recordPick() {
 if (pickLists.isEmpty()) { System.out.println("No pick lists exist."); return; }
   int pid = readInt("PickList ID to record pick for: ");
 PickList pl = pickLists.get(pid);
 if (pl == null) { System.out.println("PickList not found."); return; }
 System.out.println("Recording pick for PickList " + pid);
 for (PickTask task : pl.getTasks()) {
 if (task.isPicked()) continue;
 System.out.println("\nTask: " + task);
 int qty = readIntNonNeg("Quantity actually picked (<= " + task.getQuantity() + "): ");
 if (qty > task.getQuantity()) {
 System.out.println("Cannot pick more than assigned. Setting to assigned quantity.");
 qty = task.getQuantity();
 } 
 String key = makeKey(task.getItem().getId(), task.getLocation().getId());
 InventoryRecord rec = inventory.get(key);
 if (rec == null || rec.getOnHand() < qty) {
 System.out.println("Inventory shortage at location " + task.getLocation().getCode() + ". Available: " + 
(rec==null?0:rec.getOnHand()));
 int can = (rec==null)?0:rec.getOnHand();
 qty = Math.min(qty, can);
 System.out.println("Adjusted picked qty to " + qty);
 }
 if (qty > 0) {
 rec.setOnHand(rec.getOnHand() - qty);
 rec.setPicked(rec.getPicked() + qty);
 }
 task.setPickedQuantity(qty);
 task.setPicked(true);
 System.out.println("Recorded pick: picked " + qty);
 }
 System.out.println("PickList status: " + pl.pickingStatus());
 System.out.println(pl.summary());
 }
 private static void createPack() {
 if (pickLists.isEmpty()) { System.out.println("No pick lists."); return; }
   int pid = readInt("PickList ID to create pack from: ");
 PickList pl = pickLists.get(pid);
 if (pl == null) { System.out.println("PickList not found."); return; }
 if (!pl.hasAnyPicked()) {
 System.out.println("No picks recorded for this pick list. Pick before packing.");
 return;
 }
 Pack pack = new Pack(packSeq++, pl);
 for (PickTask t : pl.getTasks()) {
 int confirmed = 0;
 if (t.isPicked()) {
 confirmed = readIntNonNeg("Confirm picked qty for item " + t.getItem().getName()
 + " from location " + t.getLocation().getCode() + " (picked " + t.getPickedQuantity() + "): ");
 if (confirmed > t.getPickedQuantity()) {
 System.out.println("Confirmed > picked; setting to picked qty.");
 confirmed = t.getPickedQuantity();
 }
 }
 pack.addPackedLine(t, confirmed);
 }
 packs.put(pack.getId(), pack);
 System.out.println("Created Pack ID " + pack.getId());
 System.out.println(pack.summary());
 }
 private static void shipOrder() {
 if (packs.isEmpty()) { System.out.println("No packs available."); return; }
 int packId = readInt("Pack ID to ship: ");
 Pack pack = packs.get(packId);
 if (pack == null) { System.out.println("Pack not found."); return; }
 if (!pack.isAllConfirmed()) {
 System.out.println("Cannot ship: pack not fully confirmed. Finish packing.");
 System.out.println(pack.summary());
 return;
 }
   Shipment sh = new Shipment(shipmentSeq++, pack);
 shipments.put(sh.getId(), sh);
 System.out.println("Created shipment ID " + sh.getId());
 System.out.println(sh.manifest());
 sh.setDispatched(true);
 System.out.println("Shipment dispatched.");
 }
 private static void inventorySummary() {
 System.out.println("\n--- Inventory Snapshot by Item & Location ---");
 List<Item> its = new ArrayList<>(items.values());
 its.sort(Comparator.comparingInt(Item::getId));
 for (Item it : its) {
 System.out.println("Item " + it.getId() + " - " + it.getName());
 for (Location loc : locations.values()) {
 String key = makeKey(it.getId(), loc.getId());
 InventoryRecord rec = inventory.get(key);
 if (rec != null && (rec.getOnHand() > 0 || rec.getPicked() > 0)) {
 System.out.println(" Loc " + loc.getCode() + " => On-hand: " + rec.getOnHand() + ", Picked(not yet 
packed): " + rec.getPicked());
 } else {
 System.out.println(" Loc " + loc.getCode() + " => On-hand: " + ((rec==null)?0:rec.getOnHand()) + ", 
Picked: " + ((rec==null)?0:rec.getPicked()));
 }
 }
 }
 }
 private static void showAllPickPackSummaries() {
 System.out.println("\n--- Pick Lists ---");
 if (pickLists.isEmpty()) System.out.println("No pick lists.");
 else {
 for (PickList pl : pickLists.values()) System.out.println(pl.summary());
 }
 System.out.println("\n--- Packs ---");
 if (packs.isEmpty()) System.out.println("No packs.");
 else {
for (Pack p : packs.values()) System.out.println(p.summary());
 }
 System.out.println("\n--- Shipments ---");
 if (shipments.isEmpty()) System.out.println("No shipments.");
 else {
 for (Shipment s : shipments.values()) System.out.println(s.manifest());
 }
 }
 private static String input(String prompt) {
 System.out.print(prompt);
 return sc.nextLine();
 }
 private static int readInt(String prompt) {
 while (true) {
 String s = input(prompt).trim();
 try {
 return Integer.parseInt(s);
 } catch (NumberFormatException e) {
 System.out.println("Enter a valid integer.");
 }
 }
 }
 private static int readIntNonNeg(String prompt) {
 while (true) {
 int v = readInt(prompt);
 if (v < 0) {
 System.out.println("Enter non-negative integer.");
 } else return v;
 }
 }
 private static int readInt(String prompt, Set<Integer> legal) {
 while (true) {
 int v = readInt(prompt);
 if (!legal.contains(v)) {

System.out.println("Invalid ID. Valid IDs: " + legal);
 } else return v;
 }
 }
 private static String makeKey(int itemId, int locId) {
 return itemId + ":" + locId;
 }
 private static int totalAvailableForItem(int itemId) {
 int sum = 0;
 for (Location loc : locations.values()) {
 InventoryRecord r = inventory.get(makeKey(itemId, loc.getId()));
 if (r != null) sum += r.getOnHand();
 }
 return sum;
 }
 static class Item {
 private int id;
 private String name;
 public Item(int id, String name) { this.id = id; this.name = name; }
 public int getId() { return id; }
 public String getName() { return name; }
 public String toString() { return "Item[" + id + ":" + name + "]"; }
 }
 static class Location {
 private int id;
 private String code;
 public Location(int id, String code) { this.id = id; this.code = code; }
 public int getId() { return id; }
 public String getCode() { return code; }
 public String toString() { return "Location[" + id + ":" + code + "]"; }
 }
 static class InventoryRecord {
 private Item item;
 private Location location;

private int onHand;
 private int picked;
 public InventoryRecord(Item item, Location location, int onHand) {
 this.item = item; this.location = location; this.onHand = onHand; this.picked = 0;
 }
 public Item getItem() { return item; }
 public Location getLocation() { return location; }
 public int getOnHand() { return onHand; }
 public void setOnHand(int onHand) { this.onHand = onHand; }
 public int getPicked() { return picked; }
 public void setPicked(int picked) { this.picked = picked; }
 public String toString() {
 return "InvRec[item=" + item.getName() + ",loc=" + location.getCode() + ",onHand=" + onHand + 
",picked=" + picked + "]";
 }
 }
 static class PickList {
 private int id;
 private List<PickTask> tasks = new ArrayList<>();
 private LocalDateTime createdAt = LocalDateTime.now();
 public PickList(int id) { this.id = id; }
 public int getId() { return id; }
 public void addTask(PickTask t) { tasks.add(t); }
 public List<PickTask> getTasks() { return tasks; }
 public boolean hasAnyPicked() {
 for (PickTask t : tasks) if (t.isPicked()) return true;
 return false;
 }
 public String pickingStatus() {
 boolean allPicked = true;
 boolean anyPicked = false;
 for (PickTask t : tasks) {
 if (!t.isPicked()) allPicked = false;
 else anyPicked = true;

}
 if (allPicked) return "All tasks picked";
 if (anyPicked) return "Partially picked";
 return "Not picked";
 }
 public String summary() {
 StringBuilder sb = new StringBuilder();
 sb.append("PickList[").append(id).append("] createdAt=").append(createdAt).append("\n");
 for (PickTask t : tasks) sb.append(" ").append(t).append("\n");
 return sb.toString();
 }
 }
 static class PickTask {
 private Item item;
 private Location location;
 private int quantity; 
 private boolean picked = false;
 private int pickedQuantity = 0;
 public PickTask(Item item, Location location, int quantity) {
 this.item = item; this.location = location; this.quantity = quantity;
 }
 public Item getItem() { return item; }
 public Location getLocation() { return location; }
 public int getQuantity() { return quantity; }
 public boolean isPicked() { return picked; }
 public void setPicked(boolean p) { this.picked = p; }
 public int getPickedQuantity() { return pickedQuantity; }
 public void setPickedQuantity(int q) { this.pickedQuantity = q; }
 public String toString() {
 return "PickTask[item=" + item.getName() + ", loc=" + location.getCode() + ", assigned=" + quantity +
 ", picked=" + pickedQuantity + (picked ? ", DONE" : "") + "]";
 }
 }
 static class Pack {
   private int id;
 private PickList pickList;
 private Map<PickTask, Integer> confirmedQuantities = new LinkedHashMap<>(); 
 private LocalDateTime createdAt = LocalDateTime.now();
 public Pack(int id, PickList pickList) {
 this.id = id; this.pickList = pickList;
 }
 public int getId() { return id; }
 public PickList getPickList() { return pickList; }
 public void addPackedLine(PickTask task, int confirmedQty) {
 confirmedQuantities.put(task, confirmedQty);
 }
 public boolean isAllConfirmed() {
 for (Map.Entry<PickTask,Integer> e : confirmedQuantities.entrySet()) {
 PickTask t = e.getKey();
 int conf = e.getValue();
 if (conf != t.getPickedQuantity()) return false;
 }
 return true;
 }
 public String summary() {
 StringBuilder sb = new StringBuilder();
 sb.append("Pack[").append(id).append("] from PickList ").append(pickList.getId()).append(" 
createdAt=").append(createdAt).append("\n");
 for (Map.Entry<PickTask,Integer> e : confirmedQuantities.entrySet()) {
 PickTask t = e.getKey();
 int conf = e.getValue();
 sb.append(" Item ").append(t.getItem().getName()).append(" Loc ").append(t.getLocation().getCode())
 .append(" assigned=").append(t.getQuantity()).append(" picked=").append(t.getPickedQuantity())
 .append(" confirmed=").append(conf);
 if (t.getPickedQuantity() != conf) sb.append(" <-- DISCREPANCY");
 sb.append("\n");
 }
 sb.append("All confirmed? ").append(isAllConfirmed() ? "YES" : "NO").append("\n");
   
   
   return sb.toString();
 }
 }
 static class Shipment {
 private int id;
 private Pack pack;
 private LocalDateTime createdAt = LocalDateTime.now();
 private boolean dispatched = false;
 public Shipment(int id, Pack pack) {
 this.id = id; this.pack = pack;
 }
 public int getId() { return id; }
 public Pack getPack() { return pack; }
 public void setDispatched(boolean d) { this.dispatched = d; }
 public String manifest() {
 StringBuilder sb = new StringBuilder();
 sb.append("Shipment[").append(id).append("] createdAt=").append(createdAt).append("\n");
 Map<String, Integer> totals = new HashMap<>();
 for (Map.Entry<PickTask,Integer> e : pack.confirmedQuantities.entrySet()) {
 PickTask t = e.getKey();
 int qty = e.getValue();
 String name = t.getItem().getName();
 totals.put(name, totals.getOrDefault(name, 0) + qty);
 }
 sb.append("Items:\n");
 for (Map.Entry<String,Integer> e : totals.entrySet()) {
 sb.append(" ").append(e.getKey()).append(" x ").append(e.getValue()).append("\n");
 }
 sb.append("Status: ").append(dispatched ? "DISPATCHED" : "CREATED").append("\n");
 return sb.toString();
 }
 }
}

   

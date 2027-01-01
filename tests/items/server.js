import * as mc from "@minecraft/server";
const S=mc.system, W=mc.world, log=(...a)=>console.warn("S|"+a.join("|"));
const pause=n=>new Promise(r=>S.runTimeout(r,n));
const sh=s=>s?{id:s.typeId.replace("minecraft:",""),n:s.amount,max:s.maxAmount,dmg:s.getComponent("durability")?.damage}:null;
async function read(p){
  const ids=mc.ItemTypes.getAll().map(t=>t.id), c=p.getComponent("inventory").container; log("total",ids.length);
  for(let b=0;b*36<ids.length;b++){
    c.clearAll(); 
    for(let i=0;i<36&&b*36+i<ids.length;i++){ try{ c.setItem(i,new mc.ItemStack(ids[b*36+i],1)); log("read",b,i,ids[b*36+i]); }catch(e){ log("readerr",b,i,ids[b*36+i],String(e)); } }
    await pause(12); p.sendMessage("IT|read|"+b); await pause(8);
  }
  log("READDONE");
}

const EAT=/^(apple|baked_potato|beef|beetroot|beetroot_soup|bread|carrot|chicken|chorus_fruit|cod|cooked_.*|cookie|dried_kelp|enchanted_golden_apple|glow_berries|golden_apple|golden_carrot|melon_slice|milk_bucket|mushroom_stew|mutton|poisonous_potato|porkchop|potato|potion|ominous_bottle|pufferfish|pumpkin_pie|rabbit|rabbit_stew|rotten_flesh|salmon|spider_eye|suspicious_stew|sweet_berries|tropical_fish)$/;
const HOLD={honey_bottle:46,bow:25,crossbow:32,trident:16,spyglass:12,goat_horn:10,brush:20,shield:10};
const st=b=>{ if(!b) return "?"; const s=b.permutation.getAllStates(); return b.typeId.replace("minecraft:","")+JSON.stringify(s); };
async function use(p,lane,ids,floor,aim){ const one=floor?.endsWith("!"); if(one) floor=floor.slice(0,-1);
  const d=p.dimension, X=lane*64, Y=100, c=p.getComponent("inventory").container, eq=p.getComponent("equippable");
  let n=0;
  for(const id of ids){  n++; const nm=id.replace("minecraft:","");
   try{
    for(const e of d.getEntities({location:{x:X,y:Y,z:3},maxDistance:40})) if(e.typeId!=="minecraft:player") e.remove();
    d.runCommand(`fill ${X-5} ${Y+1} -5 ${X+5} ${Y+8} 9 air`); d.runCommand(`fill ${X-5} ${Y-1} -5 ${X+5} ${Y-1} 9 stone`); d.runCommand(`fill ${X-5} ${Y} -5 ${X+5} ${Y} 9 grass_block`);
    const B=aim==="side"||aim==="up"?Y+1:aim==="under"?Y+3:Y; let mob, baby;
    if(floor&&floor.startsWith("mob:")){ mob=d.spawnEntity("minecraft:"+floor.slice(4),{x:X+.5,y:Y+1,z:2.2}); baby=mob.hasComponent("is_baby"); mob.addEffect("slowness",600,{amplifier:200,showParticles:false}); if(/horse|wolf|nautilus/.test(floor)) try{mob.getComponent("tameable")?.tame(p); mob.getComponent("tamemount")?.tame(false);}catch(e){} try{mob.triggerEvent("minecraft:ageable_grow_up")}catch(e){} }
    else if(floor==="pond") d.runCommand(`fill ${X-3} ${Y} 1 ${X+3} ${Y} 7 water`);
    else if(floor&&floor!=="grass_block") d.runCommand(`setblock ${X} ${B} 2 ${floor.replace(/;/g,",").replace("("," [").replace(")","]")}`);
    if(/sign/.test(floor??"")) d.getBlock({x:X,y:B,z:2}).getComponent("sign").setText("hello");
    if(/^(sugar_cane)$/.test(nm)) d.runCommand(`setblock ${X+1} ${Y} 2 water`);
    p.teleport({x:X+.5,y:Y+1,z:.2},{rotation:{x:35,y:0}}); p.extinguishFire(); for(const e of p.getEffects()) p.removeEffect(e.typeId); p.addEffect("resistance",400,{amplifier:4,showParticles:false}); p.getComponent("health").resetToMaxValue();
    try{p.getComponent("player.hunger").setCurrentValue(6); p.getComponent("player.saturation").setCurrentValue(0);}catch(e){}
    c.clearAll(); for(const s of ["Head","Chest","Legs","Feet","Offhand"]) eq.setEquipment(s,undefined);
    const it=new mc.ItemStack(id,1); it.amount=one&&!mob?1:Math.min(3,it.maxAmount); c.setItem(0,it); if(nm==="bow"||nm==="crossbow") c.setItem(5,new mc.ItemStack("arrow",5));
    const hold=floor?.startsWith("cauldron")?0:EAT.test(nm)?36:(HOLD[nm]??0), a=(aim&&aim!=="-")?(aim==="up"?"top":aim):(floor!=="grass_block"&&floor?"top":0)||((EAT.test(nm)&&!/carrot|potato|berries/.test(nm))||HOLD[nm]?"air":"top");
    await pause(mob&&one?45:9); p.sendMessage(`IT|use|${n}|${nm}|${X}|${B}|2|${a}|${hold}`); await pause(hold+19);
    const at=(x,y,z)=>st(d.getBlock({x,y,z})), hu=(()=>{try{return p.getComponent("player.hunger").currentValue+"/"+p.getComponent("player.saturation").currentValue}catch(e){return "?"}})();
    if(/sign/.test(floor??"")){ const g=d.getBlock({x:X,y:B,z:2}).getComponent("sign"); log("sign",nm,g?.getText(),g?.getTextDyeColor(),g?.isWaxed); }
    if(mob) log("mob",nm,"born baby",baby,"tamed",mob.hasComponent?.("is_tamed"),mob.isValid?mob.typeId:"gone",mob.hasComponent?.("is_baby"),mob.getComponent?.("color")?.value);
    log("use",n,nm,floor||"grass_block",JSON.stringify(sh(c.getItem(0))),JSON.stringify(sh(c.getItem(1))),at(X,B,2)+(/sign/.test(floor??"")?"":""),at(X,aim==="under"?B-1:B+1,2),at(X,aim==="under"?B-2:B+2,2),at(X,B,1),d.getEntities({location:{x:X,y:Y,z:3},maxDistance:40}).filter(e=>e.id!==p.id).map(e=>e.typeId.replace("minecraft:","")).sort().join(","),hu,["Head","Chest","Legs","Feet"].map(s=>eq.getEquipment(s)?.typeId??"").join(","));
   }catch(x){ log("useerr",n,nm,String(x)); await pause(5); }
  }
  log("LANEDONE",lane);
}

async function variants(p){
  const V=[]; const add=(n,k)=>{for(let i=0;i<k;i++)V.push([n,i]);};
  add("potion",47);add("splash_potion",47);add("lingering_potion",47);add("arrow",49);add("banner",16);add("bed",16);add("goat_horn",8);add("empty_map",3);add("ominous_bottle",5);add("suspicious_stew",14);add("firework_star",16);
  const c=p.getComponent("inventory").container;
  for(let b=0;b*36<V.length;b++){ c.clearAll();
    for(let i=0;i<36&&b*36+i<V.length;i++){ const [n,d]=V[b*36+i]; let r=0; try{ r=p.runCommand(`replaceitem entity @s ${i<9?"slot.hotbar "+i:"slot.inventory "+(i-9)} ${n} 1 ${d}`).successCount; }catch(e){ r=String(e); } const it=c.getItem(i); log("var",b,i,n,d,r,it?.localizationKey,JSON.stringify(it?.getComponent("potion")?{e:it.getComponent("potion").potionEffectType?.id}:{})); }
    await pause(12); p.sendMessage("IT|read|v"+b); await pause(8);
  }
  // every enchantment on a book
  const E=mc.EnchantmentTypes?.getAll?.()??[]; log("enchants",E.length);
  for(let b=0;b*36<E.length;b++){ c.clearAll(); for(let i=0;i<36&&b*36+i<E.length;i++){ const t=E[b*36+i]; const it=new mc.ItemStack("enchanted_book",1); try{ it.getComponent("enchantable").addEnchantment({type:t,level:t.maxLevel}); c.setItem(i,it); log("ench",b,i,t.id,t.maxLevel);}catch(e){log("encherr",t.id,String(e));} } await pause(12); p.sendMessage("IT|read|e"+b); await pause(8); }
  log("USEDONE");
}
async function creative(p,k,K){
  const c=p.getComponent("inventory").container; p.runCommand("gamemode creative @s"); await pause(20);
  for(let f=k*9;f<1800;f+=9*K){ c.clearAll(); await pause(3); p.sendMessage("IT|creative|"+f); await pause(9);
    for(let i=0;i<9;i++){ const it=c.getItem(i); log("cre",f+i,it?it.typeId.slice(10):"-",it?.amount??0,it?.localizationKey??""); } }
  p.runCommand("gamemode survival @s");
}
async function tab(p,k,K){
  const c=p.getComponent("inventory").container; p.runCommand("gamemode creative @s"); await pause(20);
  for(let f=k*9;f<480;f+=9*K){ c.clearAll(); await pause(3); p.sendMessage("IT|tab|"+f); await pause(12); p.sendMessage("IT|tabr|"+f); await pause(3);
    for(let i=0;i<9;i++){ const it=c.getItem(i); log("tab",f+i,it?it.typeId.slice(10):"-",it?.localizationKey??"",it?.getComponent("potion")?.potionEffectType?.id??"",JSON.stringify(it?.getComponent("enchantable")?.getEnchantments().map(e=>e.type.id+e.level)??[])); } }
}
S.afterEvents.scriptEventReceive.subscribe(async e=>{
  const p=W.getAllPlayers()[0];
  try{ if(e.id==="it:read") await read(p); if(e.id==="it:use"){ const ps=W.getAllPlayers(), ids=mc.ItemTypes.getAll().map(t=>t.id); await Promise.all(ps.map((q,k)=>use(q,k+1,ids.filter((_,i)=>i%ps.length===k)))); log("USEDONE"); }
   if(e.id==="it:some"){ const [fl,aim,list]=e.message.split(" "); const ps=W.getAllPlayers(), ids=list.split(",").map(x=>"minecraft:"+x); await Promise.all(ps.map((q,k)=>use(q,k+1,ids.filter((_,i)=>i%ps.length===k),fl,aim==="-"?undefined:aim))); log("USEDONE"); }
   if(e.id==="it:creative"){ const ps=W.getAllPlayers(); await Promise.all(ps.map((q,k)=>creative(q,k,ps.length))); log("USEDONE"); }
   if(e.id==="it:tab"){ const ps=W.getAllPlayers(); await Promise.all(ps.map((q,k)=>tab(q,k,ps.length))); log("USEDONE"); }
   if(e.id==="it:var") await variants(p);
   if(e.id==="it:java"){p.sendMessage("IT|java");} }catch(x){ log("CRASH",String(x),x.stack); }
});

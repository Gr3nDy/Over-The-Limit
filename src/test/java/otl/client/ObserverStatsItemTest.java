package otl.client;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.util.UUID;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.junit.Test;
import static org.junit.Assert.*;

public class ObserverStatsItemTest {
    private static ItemStack stack(){return new ItemStack(new Item());}
    private static ItemStack head(){return ObserverStatsItem.decorate(new ItemStack(new Item()),null);}

    @Test public void slotAndNameMatchTheObserverItem(){
        assertEquals(4,ObserverStatsItem.SLOT);
        assertEquals("\u00a7c\u00a7lPlayer Stats",ObserverStatsItem.NAME);
        assertEquals("\u00a77Click to open player's stats",ObserverStatsItem.LORE);
    }

    @Test public void onlyRightClickOnOurHeadInOurWorldOpensStats(){
        for(PlayerInteractEvent.Action action:PlayerInteractEvent.Action.values()){
            boolean right=action==PlayerInteractEvent.Action.RIGHT_CLICK_AIR||action==PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK;
            assertEquals(right,ObserverStatsItem.shouldOpen(action,true,true,true));
            assertFalse(ObserverStatsItem.shouldOpen(action,false,true,true));
            assertFalse(ObserverStatsItem.shouldOpen(action,true,false,true));
            assertFalse(ObserverStatsItem.shouldOpen(action,true,true,false));
        }
    }

    @Test public void itemHasRedNameGrayLoreAndSkullOwner(){
        UUID id=UUID.fromString("12345678-1234-5678-1234-567812345678");
        GameProfile profile=new GameProfile(id,"Gr3nDy");
        profile.getProperties().put("textures",new Property("textures","abc","sig"));
        ItemStack stack=ObserverStatsItem.decorate(stack(),profile);
        NBTTagCompound display=stack.getTagCompound().getCompoundTag("display");
        assertEquals("\u00a7c\u00a7lPlayer Stats",display.getString("Name"));
        assertEquals("\u00a77Click to open player's stats",display.getTagList("Lore",8).getStringTagAt(0));
        assertTrue(ObserverStatsItem.hasTextures(stack));
        assertTrue(ObserverStatsItem.isHead(stack));
        assertTrue(ObserverStatsItem.isHead(stack.copy()));
        NBTTagCompound tag=ObserverStatsItem.skullTag(profile);
        assertEquals("Gr3nDy",tag.getString("Name"));
        assertEquals(id.toString(),tag.getString("Id"));
        assertEquals(1,tag.getCompoundTag("Properties").getTagList("textures",10).tagCount());
    }

    @Test public void onlyAProfileWithTexturesIsUsedForTheHeadSkin(){
        UUID id=UUID.fromString("12345678-1234-5678-1234-567812345678");
        GameProfile plain=new GameProfile(id,"Gr3nDy");
        assertFalse(ObserverStatsItem.hasTextures(plain));
        assertFalse(ObserverStatsItem.hasTextures(ObserverStatsItem.decorate(stack(),plain)));
        GameProfile with=ObserverStatsItem.textured(plain,new Property("textures","abc"));
        assertTrue(ObserverStatsItem.hasTextures(with));
        assertFalse(ObserverStatsItem.hasTextures(plain));
    }

    @Test public void onlyPlayerMainInventorySlotsCanHoldTheHead(){
        InventoryPlayer inv=new InventoryPlayer(null);
        assertEquals(5,ObserverStatsItem.playerIndex(new Slot(inv,5,0,0),inv));
        assertEquals(-1,ObserverStatsItem.playerIndex(new Slot(inv,36,0,0),inv));
        assertEquals(-1,ObserverStatsItem.playerIndex(new Slot(new InventoryBasic("x",false,9),0,0,0),inv));
        assertEquals(-1,ObserverStatsItem.playerIndex(null,inv));
    }

    @Test public void stateGrantsMovesDropsAndComesBackAfterLeavingObserver(){
        InventoryPlayer inv=new InventoryPlayer(null);
        ItemStack real=stack(),fake=head(),server=stack();
        inv.mainInventory[4]=real;
        ObserverStatsItem.State s=new ObserverStatsItem.State(fake);
        assertTrue(s.grant(inv));
        assertSame(fake,inv.mainInventory[4]);
        assertSame(real,s.replaced);
        assertFalse(s.grant(inv));

        inv.mainInventory[20]=stack();
        assertTrue(s.pick(inv));
        assertSame(fake,inv.getItemStack());
        assertNull(inv.mainInventory[4]);
        assertFalse(s.place(inv,20));
        assertTrue(s.place(inv,4));
        assertNull(inv.getItemStack());
        assertSame(fake,inv.mainInventory[4]);
        assertSame(real,s.replaced);

        assertTrue(s.move(inv,2));
        assertSame(fake,inv.mainInventory[2]);
        assertSame(real,inv.mainInventory[4]);
        assertNull(s.replaced);

        inv.mainInventory[2]=server;
        s.tick(inv);
        assertSame(fake,inv.mainInventory[2]);
        assertSame(server,s.replaced);

        s.drop(inv);
        assertTrue(s.dropped);
        assertSame(server,inv.mainInventory[2]);
        assertSame(real,inv.mainInventory[4]);
        s.tick(inv);
        s.grant(inv);
        assertSame(server,inv.mainInventory[2]);
        assertSame(real,inv.mainInventory[4]);

        s.leave(inv);
        assertFalse(s.dropped);
        assertTrue(s.grant(inv));
        assertSame(fake,inv.mainInventory[4]);
    }

    @Test public void headCanMoveThroughEmptySlotsAndWithHotbarKeys(){
        InventoryPlayer inv=new InventoryPlayer(null);
        ItemStack fake=head();
        inv.mainInventory[4]=stack();
        ObserverStatsItem.State s=new ObserverStatsItem.State(fake);
        s.grant(inv);
        assertTrue(s.pick(inv));
        assertTrue(s.place(inv,20));
        assertSame(fake,inv.mainInventory[20]);
        assertNull(s.replaced);
        assertNotNull(inv.mainInventory[4]);
        assertTrue(s.quickMove(inv));
        assertSame(fake,inv.mainInventory[0]);
        assertNull(inv.mainInventory[20]);
        assertTrue(s.move(inv,6));
        assertSame(fake,inv.mainInventory[6]);
        assertNull(inv.mainInventory[0]);
    }

    @Test public void droppedFromCursorRestoresServerUpdateAndStaysGone(){
        InventoryPlayer inv=new InventoryPlayer(null);
        ItemStack real=stack(),fake=head(),server=stack();
        inv.mainInventory[4]=real;
        ObserverStatsItem.State s=new ObserverStatsItem.State(fake);
        s.grant(inv);
        assertTrue(s.pick(inv));
        inv.mainInventory[4]=server;
        s.tick(inv);
        assertNull(inv.mainInventory[4]);
        assertSame(server,s.replaced);
        s.drop(inv);
        assertSame(server,inv.mainInventory[4]);
        assertNull(inv.getItemStack());
        assertTrue(s.dropped);
    }

    @Test public void refreshedSkinReplacesSameStackInSlotAndCursor(){
        InventoryPlayer inv=new InventoryPlayer(null);
        ItemStack fake=head(),next=head(),third=head();
        ObserverStatsItem.State s=new ObserverStatsItem.State(fake);
        s.grant(inv);
        s.refresh(inv,next);
        assertSame(next,inv.mainInventory[4]);
        assertSame(next,s.fake);
        assertTrue(s.pick(inv));
        s.refresh(inv,third);
        assertSame(third,inv.getItemStack());
        assertSame(third,s.fake);
        s.restore(inv);
        assertNull(inv.getItemStack());
        assertNull(inv.mainInventory[4]);
    }

    @Test public void aMoveThatBypassesTheHandlerNeverDuplicatesTheHead(){
        InventoryPlayer inv=new InventoryPlayer(null);
        ItemStack real=stack(),fake=head();
        inv.mainInventory[4]=real;
        ObserverStatsItem.State s=new ObserverStatsItem.State(fake);
        s.grant(inv);
        // Vanilla-style pick up: cursor takes the head, the original slot empties, no second head is injected.
        inv.mainInventory[4]=null;
        inv.setItemStack(fake);
        s.tick(inv);
        assertTrue(s.carried);
        assertSame(fake,inv.getItemStack());
        assertNull(inv.mainInventory[4]);
        // Vanilla-style place into another slot: the head follows and the hidden stack comes back.
        inv.mainInventory[20]=fake;
        inv.setItemStack(null);
        s.tick(inv);
        assertFalse(s.carried);
        assertEquals(20,s.slot);
        assertSame(fake,inv.mainInventory[20]);
        assertSame(real,inv.mainInventory[4]);
        assertNull(s.replaced);
        // A stale duplicate copy is removed, never kept alongside the real head.
        inv.mainInventory[3]=fake;
        s.tick(inv);
        assertSame(fake,inv.mainInventory[20]);
        assertNull(inv.mainInventory[3]);
    }

    @Test public void headOnCursorIsNeverAlsoLeftInItsSlot(){
        InventoryPlayer inv=new InventoryPlayer(null);
        ItemStack real=stack(),fake=head();
        inv.mainInventory[4]=real;
        ObserverStatsItem.State s=new ObserverStatsItem.State(fake);
        s.grant(inv);
        inv.setItemStack(fake);
        s.tick(inv);
        assertTrue(s.carried);
        assertSame(fake,inv.getItemStack());
        assertNull(inv.mainInventory[4]);
        s.drop(inv);
        assertNull(inv.getItemStack());
        assertSame(real,inv.mainInventory[4]);
        assertTrue(s.dropped);
    }

    @Test public void copiedHeadStacksAreStillTreatedAsTheOneHead(){
        InventoryPlayer inv=new InventoryPlayer(null);
        ItemStack real=stack(),fake=head();
        inv.mainInventory[ObserverStatsItem.SLOT]=real;
        ObserverStatsItem.State s=new ObserverStatsItem.State(fake);
        s.grant(inv);
        // Vanilla swaps and shift-clicks can put ItemStack.copy() of the head in a slot or on the cursor.
        inv.mainInventory[20]=fake.copy();
        s.tick(inv);
        assertTrue(ObserverStatsItem.isHead(inv.mainInventory[ObserverStatsItem.SLOT]));
        assertNull(inv.mainInventory[20]);
        inv.mainInventory[ObserverStatsItem.SLOT]=null;
        inv.setItemStack(fake.copy());
        s.tick(inv);
        assertTrue(s.carried);
        assertTrue(ObserverStatsItem.isHead(inv.getItemStack()));
        assertNull(inv.mainInventory[ObserverStatsItem.SLOT]);
        assertTrue(s.place(inv,20));
        assertSame(fake,inv.mainInventory[20]);
        assertSame(real,inv.mainInventory[ObserverStatsItem.SLOT]);
        assertNull(inv.getItemStack());
    }
}

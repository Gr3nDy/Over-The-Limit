package otl.client;

import java.util.*;
import net.minecraft.event.ClickEvent;
import org.junit.Test;
import static org.junit.Assert.*;

public class VoteBookAutoVoteTest {
    private static VoteBook.Card card(String name){
        VoteBook.Card card=new VoteBook.Card();
        card.text=name;card.click="/votenext -o "+name;card.action=ClickEvent.Action.RUN_COMMAND;
        return card;
    }

    @Test public void favoritesStillVoteAllAndRandomAddsExactlyOne(){
        boolean moduleBefore=UtilitySettings.autovote;
        boolean favoritesBefore=UtilitySettings.autoVoteFavorites,randomBefore=UtilitySettings.autoVoteRandom;
        Set<String> favoritesBeforeSet=new LinkedHashSet<>(UtilitySettings.mapFavorites);
        try{
            VoteBook.Book book=new VoteBook.Book();
            VoteBook.Card allure=card("Allure"),cherry=card("Cherry City"),third=card("Third Map"),fourth=card("Fourth Map");
            book.cards.add(allure);book.cards.add(cherry);book.cards.add(third);book.cards.add(fourth);
            UtilitySettings.mapFavorites.clear();
            UtilitySettings.mapFavorites.add("CommunityMaps/master/ctw/allure");
            UtilitySettings.mapFavorites.add("CommunityMaps/master/ctf/cherry_city");

            UtilitySettings.autovote=true;
            UtilitySettings.autoVoteFavorites=true;UtilitySettings.autoVoteRandom=true;
            List<VoteBook.Card> picks=VoteBook.autoVoteCards(book);
            assertEquals(3,picks.size());
            assertTrue(picks.contains(allure));assertTrue(picks.contains(cherry));
            int extras=0;
            for(VoteBook.Card pick:picks)if(pick==third||pick==fourth)extras++;
            assertEquals(1,extras);

            UtilitySettings.autoVoteRandom=false;
            assertEquals(new HashSet<>(Arrays.asList(allure,cherry)),new HashSet<>(VoteBook.autoVoteCards(book)));

            UtilitySettings.autoVoteFavorites=false;UtilitySettings.autoVoteRandom=true;
            picks=VoteBook.autoVoteCards(book);
            assertEquals(1,picks.size());

            UtilitySettings.autoVoteFavorites=true;
            VoteBook.Book allFavorites=new VoteBook.Book();
            allFavorites.cards.add(allure);allFavorites.cards.add(cherry);
            assertEquals(2,VoteBook.autoVoteCards(allFavorites).size());

            UtilitySettings.autoVoteFavorites=false;UtilitySettings.autoVoteRandom=false;
            assertTrue(VoteBook.autoVoteCards(book).isEmpty());
        }finally{
            UtilitySettings.autovote=moduleBefore;
            UtilitySettings.autoVoteFavorites=favoritesBefore;UtilitySettings.autoVoteRandom=randomBefore;
            UtilitySettings.mapFavorites.clear();UtilitySettings.mapFavorites.addAll(favoritesBeforeSet);
        }
    }

    /** The module is the switch: its sub-options must do nothing unless Autovote is on. */
    @Test public void theModuleOffVotesNothing(){
        boolean moduleBefore=UtilitySettings.autovote,randomBefore=UtilitySettings.autoVoteRandom;
        try{
            VoteBook.Book book=new VoteBook.Book();
            book.cards.add(card("Allure"));
            UtilitySettings.autovote=false;UtilitySettings.autoVoteRandom=true;
            assertTrue(VoteBook.autoVoteCards(book).isEmpty());
            UtilitySettings.autovote=true;
            assertEquals(1,VoteBook.autoVoteCards(book).size());
        }finally{UtilitySettings.autovote=moduleBefore;UtilitySettings.autoVoteRandom=randomBefore;}
    }

    /** A pending unvote belongs to one vote phase; a new phase or a world change drops it. */
    @Test public void aPendingUnvoteNeverOutlivesItsVotePhase() throws Exception {
        java.lang.reflect.Field field=VoteBook.class.getDeclaredField("unvoteCards");
        field.setAccessible(true);
        @SuppressWarnings("unchecked") List<VoteBook.Card> queue=(List<VoteBook.Card>)field.get(null);
        try{
            VoteBook.Card card=card("Allure");
            queue.add(card);
            VoteBook.newVoteCycle();
            assertTrue(queue.isEmpty());
            queue.add(card);
            VoteBook.INSTANCE.reset();
            assertTrue(queue.isEmpty());
        }finally{queue.clear();VoteBook.INSTANCE.reset();}
    }

    @Test public void observerAfkPausesAutovoteAtTenMinutesAndMovingResumesIt(){
        long start=1_000_000_000L;
        long tenMinutes=VoteBook.OBSERVER_AFK_NANOS;
        assertEquals(600_000_000_000L,tenMinutes);
        assertFalse(VoteBook.observerAfkDue(start,start+tenMinutes-1));
        assertTrue(VoteBook.observerAfkDue(start,start+tenMinutes));
        assertTrue(VoteBook.observerAfkDue(start,start+tenMinutes+1));
        // Mouse jitter or a tiny position correction is not movement; a real step is.
        assertFalse(VoteBook.moved(0.0001,0,0));
        assertTrue(VoteBook.moved(0.05,0,0));
        assertTrue(VoteBook.moved(0,0.2,0));
        assertTrue(VoteBook.moved(0,0,0.05));
    }

    @Test public void observersAlwaysUnvoteEvenWhenTheOptionIsOff(){
        assertFalse(VoteBook.shouldAutoUnvote(false,false));
        assertTrue(VoteBook.shouldAutoUnvote(true,false));
        assertTrue(VoteBook.shouldAutoUnvote(false,true));
        assertTrue(VoteBook.shouldAutoUnvote(true,true));
    }

    @Test public void onlyMatchEndReopensTheVotePhase() throws Exception {
        java.lang.reflect.Field voted=VoteBook.class.getDeclaredField("autoVoted");voted.setAccessible(true);
        java.lang.reflect.Method resetVotes=VoteBook.class.getDeclaredMethod("resetVotes");
        resetVotes.setAccessible(true);
        try{
            VoteBook.INSTANCE.reset();
            voted.setBoolean(null,true);

            resetVotes.invoke(VoteBook.INSTANCE); // the chat vote header and reopens must not recast
            assertTrue(voted.getBoolean(null));

            VoteBook.newVoteCycle(); // match end starts the next phase
            assertFalse(voted.getBoolean(null));
        }finally{VoteBook.INSTANCE.reset();}
    }
}

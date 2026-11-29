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
        boolean favoritesBefore=UtilitySettings.autoVoteFavorites,randomBefore=UtilitySettings.autoVoteRandom;
        Set<String> favoritesBeforeSet=new LinkedHashSet<>(UtilitySettings.mapFavorites);
        try{
            VoteBook.Book book=new VoteBook.Book();
            VoteBook.Card allure=card("Allure"),cherry=card("Cherry City"),third=card("Third Map"),fourth=card("Fourth Map");
            book.cards.add(allure);book.cards.add(cherry);book.cards.add(third);book.cards.add(fourth);
            UtilitySettings.mapFavorites.clear();
            UtilitySettings.mapFavorites.add("CommunityMaps/master/ctw/allure");
            UtilitySettings.mapFavorites.add("CommunityMaps/master/ctf/cherry_city");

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
            UtilitySettings.autoVoteFavorites=favoritesBefore;UtilitySettings.autoVoteRandom=randomBefore;
            UtilitySettings.mapFavorites.clear();UtilitySettings.mapFavorites.addAll(favoritesBeforeSet);
        }
    }

    @Test public void reopeningTheSameBookKeepsTheOncePerCycleGuard() throws Exception {
        java.lang.reflect.Field voted=VoteBook.class.getDeclaredField("autoVoted");voted.setAccessible(true);
        try{
            VoteBook.INSTANCE.reset();
            VoteBook.Book first=new VoteBook.Book();
            first.cards.add(card("Allure"));first.cards.add(card("Avalon"));
            assertTrue(VoteBook.beginBookVote(first));
            voted.setBoolean(null,true);

            VoteBook.Book reopened=new VoteBook.Book();
            reopened.cards.add(card("Avalon"));reopened.cards.add(card("Allure"));
            assertFalse(VoteBook.beginBookVote(reopened));
            assertTrue(voted.getBoolean(null));

            VoteBook.Book changed=new VoteBook.Book();
            changed.cards.add(card("Allure"));changed.cards.add(card("Hallows"));
            assertTrue(VoteBook.beginBookVote(changed));
            assertFalse(voted.getBoolean(null));
        }finally{VoteBook.INSTANCE.reset();}
    }

    @Test public void aQuietGapStartsANewCycleEvenWithTheSameMaps() throws Exception {
        java.lang.reflect.Field voted=VoteBook.class.getDeclaredField("autoVoted");voted.setAccessible(true);
        java.lang.reflect.Field at=VoteBook.class.getDeclaredField("autoVoteAt");at.setAccessible(true);
        try{
            VoteBook.INSTANCE.reset();
            VoteBook.Book book=new VoteBook.Book();
            book.cards.add(card("Allure"));book.cards.add(card("Avalon"));
            assertTrue(VoteBook.beginBookVote(book));
            voted.setBoolean(null,true);

            at.setLong(null,System.nanoTime()-31_000_000_000L);
            assertTrue(VoteBook.beginBookVote(book));
            assertFalse(voted.getBoolean(null));
        }finally{VoteBook.INSTANCE.reset();}
    }
}

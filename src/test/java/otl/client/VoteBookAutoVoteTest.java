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

    @Test public void favoritesAndRandomAreIndependentPicks(){
        boolean favoritesBefore=UtilitySettings.autoVoteFavorites,randomBefore=UtilitySettings.autoVoteRandom;
        Set<String> favoritesBeforeSet=new LinkedHashSet<>(UtilitySettings.mapFavorites);
        try{
            VoteBook.Book book=new VoteBook.Book();
            VoteBook.Card allure=card("Allure"),other=card("Cherry City");
            book.cards.add(allure);book.cards.add(other);
            UtilitySettings.mapFavorites.clear();
            UtilitySettings.mapFavorites.add("CommunityMaps/master/ctw/allure");
            UtilitySettings.autoVoteFavorites=true;UtilitySettings.autoVoteRandom=true;
            List<VoteBook.Card> picks=VoteBook.autoVoteCards(book);
            assertEquals(2,picks.size());assertTrue(picks.contains(allure));assertTrue(picks.contains(other));

            UtilitySettings.autoVoteRandom=false;
            picks=VoteBook.autoVoteCards(book);
            assertEquals(Collections.singletonList(allure),picks);

            UtilitySettings.autoVoteFavorites=false;UtilitySettings.autoVoteRandom=true;
            picks=VoteBook.autoVoteCards(book);
            assertEquals(1,picks.size());assertTrue(picks.get(0)==allure||picks.get(0)==other);

            UtilitySettings.autoVoteFavorites=true;
            UtilitySettings.mapFavorites.add("CommunityMaps/master/ctw/cherry_city");
            picks=VoteBook.autoVoteCards(book);
            assertEquals(2,picks.size()); // no duplicate random pick when every card is a favorite

            UtilitySettings.autoVoteFavorites=false;UtilitySettings.autoVoteRandom=false;
            assertTrue(VoteBook.autoVoteCards(book).isEmpty());
        }finally{
            UtilitySettings.autoVoteFavorites=favoritesBefore;UtilitySettings.autoVoteRandom=randomBefore;
            UtilitySettings.mapFavorites.clear();UtilitySettings.mapFavorites.addAll(favoritesBeforeSet);
        }
    }
}

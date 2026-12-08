package com.monsterra.ui.navigation;

import com.monsterra.domain.exception.GameException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SceneNavigatorTest {

    @Test
    void explainsThatFaintedTeamMustRecoverBeforeWildBattle() {
        GameException exception = new GameException(
                "All monsters in your team have fainted. Heal your team first.");

        assertEquals("Cả đội quái thú đã ngất. Hãy hồi phục tại điểm nghỉ trước khi tiếp tục chiến đấu.",
                SceneNavigator.wildBattleStartFailureMessage(exception));
    }

    @Test
    void preservesOtherWildBattleStartReasons() {
        GameException exception = new GameException("Another battle is already active.");

        assertEquals("Another battle is already active.",
                SceneNavigator.wildBattleStartFailureMessage(exception));
    }
}
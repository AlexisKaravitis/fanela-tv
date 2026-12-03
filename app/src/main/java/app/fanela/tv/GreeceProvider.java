package app.fanela.tv;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;

/**
 * Greece, exactly as before Fanela went worldwide: the rights table (Cards.channelGuess) for the expected channel,
 * then the MagentaTV and Sport24 guides and SofaScore for the exact channel, number and logo (Guide, Channels, Sofa).
 */
final class GreeceProvider implements Watch {
    private List<Guide.Airing> s24 = new ArrayList<>();

    public String id() { return "gr"; }

    public boolean guess(Match m) {
        Cards.channelGuess(m);
        m.listedBy = "";
        return m.channelKnown;
    }

    public void prepare(Context c) {
        Channels.refresh(c);
        Channels.load(c);
        s24 = Guide.sport24(c);
    }

    /** {MagentaTV airings, SofaScore airings} for the club. */
    public Object fetch(Context c, Teams.Club k, List<Match> known, String sports) {
        return new Object[]{Guide.magenta(c, k, known), Sofa.airings(c, k, known, sports)};
    }

    /**
     * Cup and basketball games no fixture feed lists, from Sport24 (null when the guide is empty): the fallback for when
     * SofaScore (SofaFeed, asked first) has not answered; a SofaScore game replaces it (Store.mergeInto).
     */
    List<Match> discover(List<Match> known, Teams.Club k, String sports) {
        return s24.isEmpty() ? null : Guide.discover(known, s24, k, sports);
    }

    @SuppressWarnings("unchecked")
    public void apply(List<Match> all, Teams.Club k, Object listings) {
        Object[] l = (Object[]) listings;
        Guide.apply(all, k, (List<Guide.Airing>) l[0], s24, (List<Guide.Airing>) l[1]);
    }

    List<Guide.Airing> sport24() { return s24; }
}

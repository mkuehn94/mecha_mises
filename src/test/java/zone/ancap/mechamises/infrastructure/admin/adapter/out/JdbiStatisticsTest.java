package zone.ancap.mechamises.infrastructure.admin.adapter.out;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import zone.ancap.mechamises.application.admin.port.in.Statistics.*;
import zone.ancap.mechamises.infrastructure.config.TestDatabase;

class JdbiStatisticsTest {
    @Test
    void groupsByHalfOpenIntervalsAndOmitsOtherAccounts() {
        var db = TestDatabase.create();
        db.useHandle(h -> {
            h.execute("""
                INSERT INTO mention(x_account_id,id,author_id,text,language,addresses_bot,received_at)
                VALUES ('','1','42','One','ENGLISH',1,100),('other','1','42','Other','ENGLISH',1,101),
                ('','2','43','Two','ENGLISH',1,200)
            """);
            h.execute(
                    "INSERT INTO draft(x_account_id,id,mention_id,text,status,written_at) VALUES ('','id','1','OK','pending',200)");
            h.execute("INSERT INTO expense(x_account_id,category,nano_usd,spent_at) VALUES ('','REPLY',5000000,150)");
        });
        var charts = new JdbiStatistics(db).charts(new Range(0, 300, 100));
        assertThat(charts).hasSize(6);
        assertThat(charts.get("mentions").values().get("received")).containsExactly(null, 1d, 1d);
        assertThat(charts.get("queues").values().get("review")).containsExactly(null, 0d, 1d);
        assertThat(charts.get("latency").values().get("median")).containsExactly(null, null, 100d);
        assertThat(charts.get("costs").values().get("model")).containsExactly(null, 0.005d, 0d);
    }
}

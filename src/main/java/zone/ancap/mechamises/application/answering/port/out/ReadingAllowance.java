package zone.ancap.mechamises.application.answering.port.out;

/** Port: tells whether the operator's budget leaves room for reading from X. */
public interface ReadingAllowance {

    boolean mayRead();
}

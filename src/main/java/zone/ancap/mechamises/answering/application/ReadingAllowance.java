package zone.ancap.mechamises.answering.application;

/** Port: tells whether the operator's budget leaves room for reading from X. */
public interface ReadingAllowance {

    boolean mayRead();
}

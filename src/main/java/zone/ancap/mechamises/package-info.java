/**
 * Mecha Mises answers libertarian questions on X, grounded in a wiki and approved by a human.
 *
 * <p>Each direct sub-package is a bounded context. Inside a context, code lives in one of three layers:
 *
 * <ul>
 *   <li>{@code domain}: the model and its rules, in plain Java without any framework.
 *   <li>{@code application}: the use cases, which reach the outside world only through ports.
 *   <li>{@code adapter}: everything that talks to the outside world, such as HTTP clients, the database and web pages.
 * </ul>
 *
 * <p>These rules are checked on every build by {@code ArchitectureTest}.
 */
package zone.ancap.mechamises;

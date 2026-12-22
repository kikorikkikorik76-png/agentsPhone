package dev.agentsphone;

interface IShell {
    void destroy() = 16777114;
    String foreground() = 1;
    boolean tap(int x, int y) = 2;
    boolean swipe(int x, int y, int x2, int y2, int ms) = 3;
}

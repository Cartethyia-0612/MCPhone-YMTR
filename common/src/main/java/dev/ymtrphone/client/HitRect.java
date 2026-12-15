package dev.ymtrphone.client;

/** Half-open pixel rectangle used for phone hit testing. */
record HitRect(int x, int y, int width, int height) {
    static HitRect empty() {
        return new HitRect(0, 0, 0, 0);
    }

    boolean isEmpty() {
        return width <= 0 || height <= 0;
    }

    HitRect intersect(HitRect other) {
        if (other == null) {
            return isEmpty() ? empty() : this;
        }
        int left = Math.max(x, other.x);
        int top = Math.max(y, other.y);
        int right = Math.min(x + width, other.x + other.width);
        int bottom = Math.min(y + height, other.y + other.height);
        return right <= left || bottom <= top ? empty() : new HitRect(left, top, right - left, bottom - top);
    }

    boolean contains(double px, double py) {
        return px >= x && px < x + width && py >= y && py < y + height;
    }
}

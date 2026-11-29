package dev.colorsetp.mistep;

/** Host publishes content padding for Shell's final side-surface transactions. */
final class SideContentPlacement {
    private static final java.util.Map<Object, float[]> offsets = new java.util.WeakHashMap<>();
    static synchronized void set(Object controller, float x, float y) {
        set(controller,x,y,0f);
    }
    static synchronized void set(Object controller,float x,float y,float skew) {
        if(controller!=null) offsets.put(controller,new float[]{x,y,skew});
    }
    static synchronized float skew(Object controller) {
        float[] value=offsets.get(controller);return value==null?0f:value[2];
    }
    static synchronized float x(Object controller) {
        float[] value = offsets.get(controller); return value == null ? 0f : value[0];
    }
    static synchronized float y(Object controller) {
        float[] value = offsets.get(controller); return value == null ? 0f : value[1];
    }
}

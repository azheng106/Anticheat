package org.example.azheng.anticheat.utils;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;

public class ReflectionUtils {
    private static final String serverVersion = Bukkit.getServer().getClass()
            .getPackage().getName().substring(23);
    private static final Class<?> EntityPlayer = getNMSClass("EntityPlayer");
    private static final Class<?> CraftPlayer = getCBClass("entity.CraftPlayer");
    private static final Class<?> World = getNMSClass("World");
    private static final Class<?> CraftWorld = getCBClass("CraftWorld");
    private static final Method getBlocks = getMethod(World, "a", getNMSClass("AxisAlignedBB"));

    public ReflectionUtils() {

    }

    public static Method getMethod(Class<?> object, String method, Class<?>... args) {
        try {
            Method methodObject = object.getMethod(method, args);
            methodObject.setAccessible(true);

            return methodObject;
        } catch (NoSuchMethodException e) {
            e.printStackTrace();
        }
        return null;
    }

    public static Object getInvokedMethod(Method method, Object object, Object... args) {
        try {
            method.setAccessible(true);
            return method.invoke(object, args);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    public static Field getField(Class<?> object, String field) {
        try {
            Field fieldObject = object.getField(field);
            fieldObject.setAccessible(true);
            return fieldObject;
        } catch (NoSuchFieldException e) {
            e.printStackTrace();
        }
        return null;
    }

    public static Object getInvokedField(Field field, Object object) {
        try {
            field.setAccessible(true);
            return field.get(object);
        } catch (IllegalAccessException e) {
            e.printStackTrace();
        }
        return null;
    }

    public static Class<?> getClass(String string) {
        try {
            return Class.forName(string);
        } catch (ClassNotFoundException e) {
            e.printStackTrace();
        }
        return null;
    }

    public static Class<?> getNMSClass(String string) {
        return getClass("net.minecraft.server." + serverVersion + "." + string);
    }

    public static Class<?> getCBClass(String string) {
        return getClass("org.bukkit.craftbukkit." + serverVersion + "." + string);
    }

    public static Object getEntityPlayer(Player player) {
        return getInvokedMethod(getMethod(CraftPlayer, "getHandle"), player);
    }

    public static Collection<?> getCollidingBlocks(Player player, Object axisAlignedBB) {
        Object world = getInvokedMethod(getMethod(CraftWorld, "getHandle"), player.getWorld());
        return (Collection<?>) getInvokedMethod(getBlocks, world, axisAlignedBB);
    }

    public static Object getBoundingBox(Player player) {
        return getInvokedMethod(getMethod(EntityPlayer, "getBoundingBox"), getEntityPlayer(player));
    }

    public static Object modifyBoundingBox(Object box, double minX, double minY, double minZ,
                                           double maxX, double maxY, double maxZ) {
        double newminX = (double) getInvokedField(getField(box.getClass(), "a"), box) + minX;
        double newminY = (double) getInvokedField(getField(box.getClass(), "b"), box) + minY;
        double newminZ = (double) getInvokedField(getField(box.getClass(), "c"), box) + minZ;
        double newmaxX = (double) getInvokedField(getField(box.getClass(), "d"), box) + maxX;
        double newmaxY = (double) getInvokedField(getField(box.getClass(), "e"), box) + maxY;
        double newmaxZ = (double) getInvokedField(getField(box.getClass(), "f"), box) + maxZ;

        try {
            return getNMSClass("AxisAlignedBB")
                    .getConstructor(double.class, double.class, double.class, double.class, double.class, double.class)
                    .newInstance(newminX, newminY, newminZ, newmaxX, newmaxY, newmaxZ);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    // ---------- Prediction engine helpers (cached, these run on every movement packet) ----------

    private static final Class<?> NMS_AABB = getNMSClass("AxisAlignedBB");
    private static final Field AABB_MIN_X = getField(NMS_AABB, "a");
    private static final Field AABB_MIN_Y = getField(NMS_AABB, "b");
    private static final Field AABB_MIN_Z = getField(NMS_AABB, "c");
    private static final Field AABB_MAX_X = getField(NMS_AABB, "d");
    private static final Field AABB_MAX_Y = getField(NMS_AABB, "e");
    private static final Field AABB_MAX_Z = getField(NMS_AABB, "f");
    private static java.lang.reflect.Constructor<?> aabbConstructor;

    /** Builds an NMS AxisAlignedBB, for passing to {@link #getCollidingBlocks}. */
    public static Object newBoundingBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        try {
            if (aabbConstructor == null) {
                aabbConstructor = NMS_AABB.getConstructor(double.class, double.class, double.class,
                        double.class, double.class, double.class);
            }
            return aabbConstructor.newInstance(minX, minY, minZ, maxX, maxY, maxZ);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    /** Reads an NMS AxisAlignedBB as {minX, minY, minZ, maxX, maxY, maxZ}. */
    public static double[] readBoundingBox(Object box) {
        try {
            return new double[]{
                    AABB_MIN_X.getDouble(box), AABB_MIN_Y.getDouble(box), AABB_MIN_Z.getDouble(box),
                    AABB_MAX_X.getDouble(box), AABB_MAX_Y.getDouble(box), AABB_MAX_Z.getDouble(box)};
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final Class<?> PACKET = getNMSClass("Packet");
    private static final Class<?> PACKET_PLAY_OUT_CHAT = getNMSClass("PacketPlayOutChat");
    private static final Class<?> I_CHAT_BASE_COMPONENT = getNMSClass("IChatBaseComponent");
    private static final Class<?> CHAT_COMPONENT_TEXT = getNMSClass("ChatComponentText");

    /** Shows {@code text} above the hotbar. Chat packet position 2 is the actionbar in 1.8. */
    public static void sendActionBar(Player player, String text) {
        try {
            Object component = CHAT_COMPONENT_TEXT.getConstructor(String.class).newInstance(text);
            Object packet = PACKET_PLAY_OUT_CHAT.getConstructor(I_CHAT_BASE_COMPONENT, byte.class)
                    .newInstance(component, (byte) 2);
            Object entityPlayer = getEntityPlayer(player);
            Object connection = entityPlayer.getClass().getField("playerConnection").get(entityPlayer);
            connection.getClass().getMethod("sendPacket", PACKET).invoke(connection, packet);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static int getPing(Player player) throws NoSuchFieldException, IllegalAccessException {
        Object entityPlayer = ReflectionUtils.getEntityPlayer(player);
        Field pingField = entityPlayer.getClass().getField("ping");
        return pingField.getInt(entityPlayer);
    }
}

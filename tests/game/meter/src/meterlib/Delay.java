package meterlib;
import io.netty.channel.*; import java.util.ArrayDeque; import java.util.concurrent.*;
/** Imitates an uneven connection: 60 ms each way plus jitter and an occasional 250 ms stall. Strictly first in, first out. */
public class Delay extends ChannelDuplexHandler {
 public static volatile Channel channel; private long in, out; private final ArrayDeque<Runnable> ins = new ArrayDeque<>(), outs = new ArrayDeque<>();
 public static void start() { var c = channel; c.eventLoop().execute(() -> c.pipeline().addFirst("meter-delay", new Delay())); }
 private static long next(long last) { var r = ThreadLocalRandom.current(); int j = Integer.getInteger("meter.jitter", 40);
  long d = 60 + (j == 0 ? 20 : r.nextInt(j) + (r.nextInt(150) == 0 ? 250 : 0)); return Math.max(last, System.nanoTime() + d * 1000000); }
 private static void run(ChannelHandlerContext c, ArrayDeque<Runnable> q, Runnable task, long at) { q.add(task); c.executor().schedule(() -> q.poll().run(), Math.max(0, at - System.nanoTime()), TimeUnit.NANOSECONDS); }
 @Override public void channelRead(ChannelHandlerContext c, Object m) { in = next(in); run(c, ins, () -> { c.fireChannelRead(m); c.fireChannelReadComplete(); }, in); }
 @Override public void write(ChannelHandlerContext c, Object m, ChannelPromise p) { out = next(out); run(c, outs, () -> c.writeAndFlush(m, p), out); }
}

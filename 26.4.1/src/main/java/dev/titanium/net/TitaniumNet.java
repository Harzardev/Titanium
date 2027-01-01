package dev.titanium.net;

import dev.titanium.core.config.Option;
import io.netty.channel.AdaptiveRecvByteBufAllocator;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelOption;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.epoll.EpollSocketChannel;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.flush.FlushConsolidationHandler;

public final class TitaniumNet {
   public static final String FLUSH_HANDLER = "titanium_flush";
   public static final String ACK_HANDLER = "titanium_ack";
   private static final int MAX_CONSOLIDATED_FLUSHES = 256;
   private static final int TRAFFIC_CLASS = 0x88;
   private static final int SMALLEST_READ = 1024;
   private static final int FIRST_READ = 8192;
   private static final int LARGEST_READ = 262144;

   private TitaniumNet() {
   }

   public static void receive(Channel channel) {
      if (Option.NETWORK_CODEC.on() && channel instanceof SocketChannel) {
         tune(channel, ChannelOption.RECVBUF_ALLOCATOR, new AdaptiveRecvByteBufAllocator(SMALLEST_READ, FIRST_READ, LARGEST_READ));
      }
   }

   public static void configure(ChannelPipeline pipeline) {
      Channel channel = pipeline.channel();
      if (pipeline.get(FLUSH_HANDLER) != null || pipeline.get(ACK_HANDLER) != null) {
         return;
      }
      if (Option.NETWORK_SOCKET.on() && channel instanceof SocketChannel) {
         tune(channel, ChannelOption.TCP_NODELAY, true);
         tune(channel, ChannelOption.IP_TOS, TRAFFIC_CLASS);
         if (EpollSupport.isEpoll(channel)) {
            pipeline.addFirst(ACK_HANDLER, EpollSupport.quickAck());
         }
      }
      if (Option.NETWORK_FLUSH.on()) {
         pipeline.addFirst(FLUSH_HANDLER, new FlushConsolidationHandler(MAX_CONSOLIDATED_FLUSHES, true));
      }
   }

   private static <T> void tune(Channel channel, ChannelOption<T> option, T value) {
      try {
         channel.config().setOption(option, value);
      } catch (RuntimeException e) {
         return;
      }
   }

   private static final class EpollSupport {
      private static final boolean AVAILABLE = available();

      private static boolean available() {
         try {
            Class.forName("io.netty.channel.epoll.EpollSocketChannel", false, TitaniumNet.class.getClassLoader());
            return true;
         } catch (ClassNotFoundException | LinkageError e) {
            return false;
         }
      }

      static boolean isEpoll(Channel channel) {
         return AVAILABLE && channel instanceof EpollSocketChannel;
      }

      static ChannelHandler quickAck() {
         return new QuickAckHandler();
      }
   }
}

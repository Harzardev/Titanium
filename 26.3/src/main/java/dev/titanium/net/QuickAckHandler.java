package dev.titanium.net;

import io.netty.channel.ChannelException;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.epoll.EpollSocketChannel;

final class QuickAckHandler extends ChannelInboundHandlerAdapter {
   private boolean supported = true;

   @Override
   public void channelActive(ChannelHandlerContext ctx) {
      this.arm(ctx);
      ctx.fireChannelActive();
   }

   @Override
   public void channelReadComplete(ChannelHandlerContext ctx) {
      this.arm(ctx);
      ctx.fireChannelReadComplete();
   }

   private void arm(ChannelHandlerContext ctx) {
      if (this.supported && ctx.channel().isActive()) {
         try {
            ((EpollSocketChannel) ctx.channel()).config().setTcpQuickAck(true);
         } catch (ChannelException e) {
            this.supported = false;
         }
      }
   }
}

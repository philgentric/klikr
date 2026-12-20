// Copyright (c) 2025 Philippe Gentric
// SPDX-License-Identifier: MIT

package klikr.util.execute;

import java.util.concurrent.*;

//**********************************************************
public class Scheduled_thread_pool
//**********************************************************
{
    private static ScheduledExecutorService executor;

    // r runs many times, with delay
    // an exception in r cancels all future runs
    //**********************************************************
    public static ScheduledFuture<?>  execute(Runnable r, long delay, TimeUnit tu)
    //**********************************************************
    {
        return get_executor().scheduleWithFixedDelay(r,delay,delay,tu);
    }

    // run r once after delay
    //**********************************************************
    public static ScheduledFuture<?> execute_once(Runnable r, int delay, TimeUnit tu)
    //**********************************************************
    {
        return get_executor().schedule(r,delay,tu);
    }


    //**********************************************************
    private static synchronized ScheduledExecutorService get_executor()
    //**********************************************************
    {
        if ( executor == null) executor = new ScheduledThreadPoolExecutor(40);
        return executor;

    }


}

// Copyright (c) 2025 Philippe Gentric
// SPDX-License-Identifier: MIT

//SOURCES ./Filesystem_modification_reporter.java
//SOURCES ./Filesystem_item_signature.java

package klikr.change.file_system_monitoring;

import klikr.util.Kontext;
import klikr.change.Change_gang;
import klikr.util.execute.Scheduled_thread_pool;
import klikr.change.old_and_new.Command;
import klikr.change.old_and_new.Old_and_new_Path;
import klikr.change.old_and_new.Status;
import klikr.util.log.Logger;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

// Polls a file or a folder every second and reports when its signature changes
// (see Filesystem_item_signature). Polling is deliberate: on macOS the JDK WatchService
// is itself a polling implementation.
//
// A failed scan (folder briefly unavailable, file being replaced, sync client busy...)
// does NOT stop the watch: it is logged once and retried at the next tick.
// The watch stops only on cancel(), on context abort, on timeout,
// or after the first change when abort_on_change is set.
//**********************************************************
public class Filesystem_item_modification_watcher
//**********************************************************
{
    private final static boolean dbg = false;
    private volatile ScheduledFuture<?> t = null;
    private volatile ScheduledFuture<?> timeout_task = null;
    private Kontext context;
    private Filesystem_item_signature signature;
    private File_status last_failure = null; // non-null while scans are failing


    //**********************************************************
    public File_status init(
            Path path,
            Filesystem_modification_reporter reporter,
            boolean abort_on_change,
            int timeout_in_minutes, // <= 0 means no timeout
            Kontext context)
    //**********************************************************
    {
        this.context = context;
        signature = new Filesystem_item_signature(context.logger());
        File_status file_status = signature.init(path);
        if (file_status != File_status.OK)
        {
            context.log("WARNING: signature failed for :"+path);
            return file_status;
        }

        Runnable r = () ->
        {
            try
            {
                check(path, reporter, abort_on_change);
            }
            catch (Throwable e)
            {
                // an exception escaping a scheduleWithFixedDelay task silently stops all future runs
                context.log(Logger.error+" Filesystem_item_modification_watcher for "+path+" check failed (will retry): "+e);
            }
        };
        // check every 1 second
        t = Scheduled_thread_pool.execute(r, 1, TimeUnit.SECONDS);

        if (timeout_in_minutes > 0)
        {
            timeout_task = Scheduled_thread_pool.execute_once(this::cancel, timeout_in_minutes, TimeUnit.MINUTES);
        }
        return File_status.OK;
    }

    //**********************************************************
    private void check(Path path, Filesystem_modification_reporter reporter, boolean abort_on_change)
    //**********************************************************
    {
        if ( context.should_abort())
        {
            cancel();
            if (dbg) context.log("Filesystem_item_modification_watcher for "+path+" aborted");
            return;
        }
        Filesystem_item_signature local = new Filesystem_item_signature(context.logger());
        File_status file_status2 = local.init(path);
        if ( file_status2 != File_status.OK )
        {
            if (last_failure != file_status2)
            {
                context.log(Logger.warning+" Filesystem_item_modification_watcher cannot scan "+path+" ("+file_status2+"), will retry every second");
            }
            last_failure = file_status2;
            return;
        }
        if (last_failure != null)
        {
            context.log(Logger.ok+" Filesystem_item_modification_watcher can scan "+path+" again");
            last_failure = null;
        }
        if (!local.is_same(signature))
        {
            if ( dbg) context.log("Filesystem_item_modification_watcher, change detected for: "+path.toAbsolutePath());
            // the file has changed (or the folder content has changed)
            signature = local; // update the signature to avoid multiple false positives !
            if ( abort_on_change) cancel(); // abort watch if changed
            reporter.report_modified();
        }
    }

    //**********************************************************
    public void cancel()
    //**********************************************************
    {
        ScheduledFuture<?> poll = t;
        if (poll != null) poll.cancel(false);
        ScheduledFuture<?> timeout = timeout_task;
        if (timeout != null) timeout.cancel(false);
    }


    //**********************************************************
    public static Filesystem_item_modification_watcher monitor_folder(Path folder_path, int timeout_in_minutes, Kontext context)
    //**********************************************************
    {
        Filesystem_modification_reporter reporter = () ->
        {
            List<Old_and_new_Path> oanps = new ArrayList<>();
            Command cmd = Command.command_move;
            Old_and_new_Path oan = new Old_and_new_Path(folder_path, folder_path, cmd, Status.a_change_occurred_in_this_folder,false);
            oanps.add(oan);
            if (dbg) context.log("Filesystem_item_modification_watcher event:"+oan.to_string());

            Change_gang.report_changes(oanps, context.owner());
        };
        Filesystem_item_modification_watcher fimw = new Filesystem_item_modification_watcher();
        if ( fimw.init(folder_path,reporter,false,timeout_in_minutes,context) == File_status.OK)
        {
            return fimw;
        }
        return null;
    }

    //**********************************************************
    public static boolean is_this_folder_showing_external_drives(Path path, Logger logger)
    //**********************************************************
    {
        String OS_name = System.getProperty("os.name");

        if ( OS_name.contains("Mac OS"))
        {
            if (path.toAbsolutePath().toString().equals("/Volumes"))
            {
                return true;
            }
            return false;
        }
        if ( OS_name.contains("Linux"))
        {
            if (path.toAbsolutePath().toString().equals("/dev"))
            {
                return true;
            }
            return false;
        }
        return false;
        // not easy on windows
//        if ( OS_name.contains("Windows"))
    }

}

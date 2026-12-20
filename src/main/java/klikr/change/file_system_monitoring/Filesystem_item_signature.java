// Copyright (c) 2025 Philippe Gentric
// SPDX-License-Identifier: MIT

package klikr.change.file_system_monitoring;

import klikr.util.log.Logger;

import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// stores the signature of a folder or a file
//
// folder: one entry per direct child: name, kind, size and last-modified time,
//         so that a file updated in place (same name, e.g. a new version synced by OneDrive)
//         is detected, not only additions, deletions and renames
// file:   size and last-modified time; the content is NOT read, because reading
//         a cloud-only (OneDrive "Files On Demand") file every second would force its download
//**********************************************************
public class Filesystem_item_signature
//**********************************************************
{
    String[] folder_signature_array; // sorted child entries, null if the item is a file
    long file_size = -1;             // file only
    long file_last_modified = -1;    // file only, in milliseconds
    final static int internal_hash_computation_buffer_size_in_bytes = 1024;
    final Logger logger;

    //**********************************************************
    public Filesystem_item_signature(Logger logger_)
    //**********************************************************
    {
        logger = logger_;
    }


    //**********************************************************
    public File_status init(Path path)
    //**********************************************************
    {
        if ( Files.isDirectory(path))
        {
            return init_folder(path);
        }
        folder_signature_array = null;
        try
        {
            BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class);
            file_size = attributes.size();
            file_last_modified = attributes.lastModifiedTime().toMillis();
        }
        catch (NoSuchFileException e)
        {
            // also happens transiently while an editor or a sync client replaces the file
            return File_status.FILE_NOT_FOUND;
        }
        catch (IOException e)
        {
            logger.log("Filesystem_item_signature cannot read attributes of " + path + " because of: " + e);
            return File_status.EXCEPTION;
        }
        return File_status.OK;
    }

    //**********************************************************
    private File_status init_folder(Path path)
    //**********************************************************
    {
        file_size = -1;
        file_last_modified = -1;
        List<String> entries = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(path))
        {
            for (Path child : stream)
            {
                entries.add(entry(child));
            }
        }
        catch (NoSuchFileException e)
        {
            return File_status.FOLDER_NOT_FOUND;
        }
        catch (IOException | RuntimeException e)
        {
            // DirectoryIteratorException (a RuntimeException) wraps errors raised while iterating
            logger.log("Filesystem_item_signature scanning failed for " + path + " because of: " + e);
            return File_status.EXCEPTION;
        }
        folder_signature_array = entries.toArray(new String[0]);
        // the listing order is OS dependent and may change between scans:
        // sort it to have a reproducible signature
        Arrays.sort(folder_signature_array);
        return File_status.OK;
    }

    //**********************************************************
    private static String entry(Path child)
    //**********************************************************
    {
        String name = String.valueOf(child.getFileName());
        try
        {
            // do not follow links: a dangling or slow link target must not break the scan
            BasicFileAttributes attributes = Files.readAttributes(child, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            // a sub-folder's size and date change when its own content changes on some file systems:
            // keep only its name and kind, this watcher is not recursive
            if (attributes.isDirectory()) return name + "\u0000d";
            String kind = attributes.isSymbolicLink() ? "l" : "f";
            return name + "\u0000" + kind + "\u0000" + attributes.size() + "\u0000" + attributes.lastModifiedTime().toMillis();
        }
        catch (IOException e)
        {
            // the child vanished between the listing and the stat: the next scan will see it gone
            return name + "\u0000?";
        }
    }


    //**********************************************************
    public static Hash_and_status get_file_hash(Path path, Logger logger)
    //**********************************************************
    {
        byte[] hash = null;
        try (FileInputStream fis = new FileInputStream(path.toFile()))
        {
            byte[] buffer = new byte[internal_hash_computation_buffer_size_in_bytes];

            MessageDigest sha = MessageDigest.getInstance("MD5");
            for (;;)
            {
                int available = fis.read(buffer, 0, internal_hash_computation_buffer_size_in_bytes);
                if ( available == -1) break;
                sha.update(buffer, 0, available);
            }
            hash = sha.digest();
        } catch (FileNotFoundException e) {
            logger.log("Filesystem_item_signature get_file_hash() fails because of: " + e);
            return new Hash_and_status(new byte[0],File_status.FILE_NOT_FOUND);
        } catch (Exception e) {
            logger.log("Filesystem_item_signature get_file_hash() fails because of: " + e);
            return new Hash_and_status(new byte[0],File_status.EXCEPTION);
        }
        return new Hash_and_status(hash,File_status.OK);
    }


    //**********************************************************
    public boolean is_same(Filesystem_item_signature other)
    //**********************************************************
    {
        if ( (folder_signature_array == null) != (other.folder_signature_array == null))
        {
            return false; // a file became a folder or the reverse
        }
        if ( folder_signature_array != null)
        {
            return Arrays.equals(folder_signature_array, other.folder_signature_array);
        }
        return file_size == other.file_size && file_last_modified == other.file_last_modified;
    }
}

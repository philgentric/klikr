// Copyright (c) 2025 Philippe Gentric
// SPDX-License-Identifier: MIT

package klikr.image_window.caching;

import klikr.image_window.Image_window;
import klikr.util.Kontext;
import klikr.util.execute.actor.Aborter;
import klikr.util.execute.actor.Message;
//import klikr.image_window.Image_window;

import java.nio.file.Path;
import java.util.Objects;

//**********************************************************
public class Image_decode_request_for_cache implements Message
//**********************************************************
{
    public final Path path;
    public final Image_window image_window;
    public final Image_cache_interface cache;
    public final Kontext context;

    //**********************************************************
    public Image_decode_request_for_cache(Path path,
                                          Image_cache_interface cache,
                                          Image_window image_window,
                                          Kontext context)
    //**********************************************************
    {
        this.path = Objects.requireNonNull(path);
        this.cache = cache;
        this.context = context;
        this.image_window = image_window;
    }

    //**********************************************************
    public static String get_key(Path path)
    //**********************************************************
    {
        return path.toAbsolutePath().toString();
    }

    //**********************************************************
    public String make_key()
    //**********************************************************
    {
        return get_key(path);
    }



    //**********************************************************
    public String get_string()
    //**********************************************************
    {
        if ( path == null)         return "path:null";

        return " path:" + path.toAbsolutePath();
    }

    //**********************************************************
    @Override
    public String thread_name()
    //**********************************************************
    {
        return "image decoding for: "+path;
    }

    @Override
    public Aborter get_aborter() {
        return context.aborter();
    }
}

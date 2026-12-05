// Copyright (c) 2025 Philippe Gentric
// SPDX-License-Identifier: MIT

package klikr.image_window.caching;

import klikr.util.cache.Clearable_RAM_cache;
import klikr.image_window.Image_context;
import klikr.image_window.Image_display_handler;

import java.nio.file.Path;

//**********************************************************
public interface Image_cache_interface extends Clearable_RAM_cache
//**********************************************************
{
    Image_context get(String key);
    void put(String key, Image_context value);
    void preload(
            Image_display_handler image_display_handler,
            boolean ultimate,
            boolean forward);
    void evict(Path path);
    void print();

}

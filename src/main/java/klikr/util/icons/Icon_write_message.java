// Copyright (c) 2025 Philippe Gentric
// SPDX-License-Identifier: MIT

package klikr.util.icons;

import klikr.util.images.Image_and_properties;
import klikr.util.execute.actor.Aborter;
import klikr.util.execute.actor.Message;

import java.nio.file.Path;

//**********************************************************
public record Icon_write_message(
        Image_and_properties iap,
        int icon_size,
        Path absolute_path,
        Aborter aborter) implements Message
//**********************************************************
{

    //**********************************************************
    @Override
    public String thread_name()
    //**********************************************************
    {
        return "Writing icon to disk cache for: " + absolute_path;
    }

    @Override
    public Aborter get_aborter() {
        return aborter;
    }


}

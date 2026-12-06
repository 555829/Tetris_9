package game.sound;

import game.SettingsManager;

import javax.sound.sampled.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.net.URL;

public class SoundManager
{
    private static final SoundManager instance = new SoundManager();
    private Clip bgm;
    public static SoundManager getInstance()
    { return instance; }

    private SettingsManager settings;

    private Clip btnClick;
    private Clip move;
    private SoundManager() {}

    public void init(SettingsManager settings)
    {
        this.settings = settings;

        btnClick = load("btnClick");
        move = load("move");
        bgm = load("bgm");

        updateBgmVolume();
    }
    public void updateBgmVolume()
    {
        if (bgm == null)
            return;

        float volume = (settings.masterVolume / 100f)
                * (settings.bgmVolume / 100f);

        if (volume <= 0f)
        {
            bgm.stop();
            return;
        }

        if (bgm.isControlSupported(FloatControl.Type.MASTER_GAIN))
        {
            FloatControl gain = (FloatControl)
                    bgm.getControl(FloatControl.Type.MASTER_GAIN);

            float db = (float) (20 * Math.log10(volume));

            gain.setValue(Math.max(gain.getMinimum(),
                    Math.min(gain.getMaximum(), db)));
        }

        if (!bgm.isRunning())
            bgm.loop(Clip.LOOP_CONTINUOUSLY);
    }
    public void playBtnClick()
    { play(btnClick); }

    public void playMove()
    { play(move); }

    private Clip load(String name)
    {
        URL url = getClass().getResource("/Sounds/" + name + ".wav");

        if (url == null)
        {
            url = getClass().getResource("/Sounds/" + name + ".waw");
        }

        if (url == null)
        {
            System.err.println("Sound not found: " + name);
            return null;
        }

        Clip clip = null;

        try (AudioInputStream stream =
                     AudioSystem.getAudioInputStream(url))
        {
            clip = AudioSystem.getClip();
            clip.open(stream);

            return clip;
        }
        catch (Exception e)
        {
            if (clip != null)
            {
                clip.close();
            }

            e.printStackTrace();
            return null;
        }
    }

    private void play(Clip clip)
    {
        if (clip == null)
        {
            return;
        }

        float volume = (settings.masterVolume / 100f)
                * (settings.fxVolume / 100f);

        if (volume <= 0f)
        {
            return;
        }

        if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN))
        {
            FloatControl gain = (FloatControl)
                    clip.getControl(FloatControl.Type.MASTER_GAIN);

            float db = (float) (20 * Math.log10(volume));

            gain.setValue(Math.max(gain.getMinimum(),
                    Math.min(gain.getMaximum(), db)));
        }

        clip.stop();
        clip.setFramePosition(0);
        clip.start();
    }


    // Button Sounds

    private final ContainerListener buttonInstaller =
            new ContainerAdapter()
            {
                @Override
                public void componentAdded(ContainerEvent e)
                {
                    installButtonSounds(e.getChild());
                }
            };

    public void installButtonSounds(Component component)
    {
        if (component instanceof AbstractButton)
        {
            AbstractButton button = (AbstractButton) component;

            if (button.getClientProperty("soundInstalled") == null)
            {
                button.addActionListener(e -> playBtnClick());
                button.putClientProperty("soundInstalled", true);
            }
        }

        if (component instanceof Container)
        {
            Container container = (Container) component;

            for (ContainerListener listener :
                    container.getContainerListeners())
            {
                if (listener == buttonInstaller)
                {
                    return;
                }
            }

            container.addContainerListener(buttonInstaller);

            for (Component child : container.getComponents())
            {
                installButtonSounds(child);
            }
        }
    }
}
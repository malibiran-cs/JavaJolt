import edu.batstateu.javajolt.ui.swing.*;
import edu.batstateu.javajolt.ui.swing.screen.SettingsScreen;
import edu.batstateu.javajolt.ui.swing.component.*;
import java.awt.*;
import javax.swing.*;

/** Settings controls and preference synchronization. Restores original preferences. */
public class SettingsIntegrationCheck {
    private static int checks;
    public static void main(String[] args) throws Exception {
        var oldTheme=AppSettings.getThemeMode(); int oldVolume=AppSettings.getMasterVolume();
        boolean oldMusic=AppSettings.isMusicEnabled(); int oldMusicVolume=AppSettings.getMusicVolume();
        boolean oldSound=AppSettings.isSoundEnabled(), oldButtons=AppSettings.isButtonSoundEnabled(), oldAnswers=AppSettings.isAnswerSoundEnabled(), oldCountdown=AppSettings.isCountdownSoundEnabled(), oldMotion=AppSettings.isReducedMotionEnabled();
        try {
            SwingUtilities.invokeAndWait(()->{
                java.util.prefs.Preferences prefs=java.util.prefs.Preferences.userNodeForPackage(AppSettings.class);
                prefs.remove("musicEnabled");prefs.remove("musicVolume");
                check(AppSettings.isMusicEnabled()&&AppSettings.getMusicVolume()==100,"Legacy missing music defaults");
                AppSettings.resetDefaults();
                SettingsScreen s=new SettingsScreen(()->{});
                var dark=find(s,ThemeOptionCard.class,"Dark mode");var light=find(s,ThemeOptionCard.class,"Light mode");
                check(dark.isSelected()&&!light.isSelected(),"Default theme selection");
                light.doClick();check(Theme.isLightMode()&&AppSettings.getThemeMode()==AppSettings.ThemeMode.LIGHT&&light.isSelected()&&!dark.isSelected(),"Light applied and saved");
                dark.doClick();check(!Theme.isLightMode()&&dark.isSelected(),"Dark applied");
                var volume=find(s,VolumeSlider.class,"Master volume");volume.setValue(47);check(AppSettings.getMasterVolume()==47,"Volume persisted");
                var music=find(s,ToggleSwitch.class,"Background music");var musicVolume=find(s,VolumeSlider.class,"Music volume");
                check(musicVolume!=volume&&music.isSelected()&&musicVolume.getValue()==100,"Two distinct accessible sliders");
                musicVolume.setValueIsAdjusting(true);musicVolume.setValue(60);check(AppSettings.getMusicVolume()==100,"Dragging does not save per tick");
                musicVolume.setValueIsAdjusting(false);check(AppSettings.getMusicVolume()==60,"Music volume committed on release");
                music.doClick();check(!AppSettings.isMusicEnabled()&&!musicVolume.isEnabled(),"Music toggle disables only music slider");
                check(find(s,RoundedButton.class,"TEST SOUND").isEnabled(),"Music off leaves SFX preview enabled");
                music.doClick();check(musicVolume.getValue()==60&&musicVolume.isEnabled(),"Music toggle preserves volume");
                var sound=find(s,ToggleSwitch.class,"All sound effects");var buttons=find(s,ToggleSwitch.class,"Button sounds");var answers=find(s,ToggleSwitch.class,"Answer feedback");var timer=find(s,ToggleSwitch.class,"Countdown sounds");var motion=find(s,ToggleSwitch.class,"Reduced motion");
                buttons.doClick();answers.doClick();timer.doClick();check(!AppSettings.isButtonSoundEnabled()&&!AppSettings.isAnswerSoundEnabled()&&!AppSettings.isCountdownSoundEnabled(),"Individual audio options");
                sound.doClick();check(musicVolume.isEnabled()&&music.isSelected(),"SFX off leaves music controls enabled");check(!AppSettings.isSoundEnabled()&&!buttons.isEnabled()&&!answers.isEnabled()&&!timer.isEnabled(),"Master switch disables subordinate controls");
                sound.doClick();check(!buttons.isSelected()&&!answers.isSelected()&&!timer.isSelected(),"Master switch preserves preferences");
                volume.setValue(0);check(!find(s,RoundedButton.class,"TEST SOUND").isEnabled(),"Preview disabled when muted");
                motion.doClick();check(AppSettings.isReducedMotionEnabled(),"Motion saved");
                MascotView mascot=find(s,MascotView.class,null);check(mascot!=null,"Mascot present");mascot.showHurt();
                try {var f=CharacterPortraitView.class.getDeclaredField("shakeFramesRemaining");f.setAccessible(true);check(f.getInt(mascot)==0,"Reduced motion prevents shake");}catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
                AppSettings.setMusicVolume(23);s.refreshFromPreferences();check(musicVolume.getValue()==23&&AppSettings.getMusicVolume()==23,"Refresh music without rewriting preferences");
                SettingsScreen reopened=new SettingsScreen(()->{});check(find(reopened,VolumeSlider.class,"Music volume").getValue()==23,"Reopening reflects music preference");
                s.refreshFromPreferences();check(volume.getValue()==0&&motion.isSelected(),"Reload preferences");
                s.restoreDefaults();check(AppSettings.isMusicEnabled()&&AppSettings.getMusicVolume()==100,"Music defaults restored");check(AppSettings.getMasterVolume()==100&&AppSettings.isSoundEnabled()&&AppSettings.isButtonSoundEnabled()&&AppSettings.isAnswerSoundEnabled()&&AppSettings.isCountdownSoundEnabled()&&!AppSettings.isReducedMotionEnabled()&&dark.isSelected(),"Restore defaults");
            });
            checkLayouts();
            System.out.println("ALL SETTINGS INTEGRATION CHECKS PASSED ("+checks+")");
        } finally {
            SwingUtilities.invokeAndWait(()->{AppSettings.setMusicEnabled(oldMusic);AppSettings.setMusicVolume(oldMusicVolume);AppSettings.setThemeMode(oldTheme);AppSettings.setMasterVolume(oldVolume);AppSettings.setSoundEnabled(oldSound);AppSettings.setButtonSoundEnabled(oldButtons);AppSettings.setAnswerSoundEnabled(oldAnswers);AppSettings.setCountdownSoundEnabled(oldCountdown);AppSettings.setReducedMotionEnabled(oldMotion);});
        }
    }
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    private static void checkLayouts() throws Exception{
        JFrame[] holder={null};
        SwingUtilities.invokeAndWait(()->holder[0]=new JFrame("Settings layout check"));
        JFrame frame=holder[0];
        try{
            for(var theme:AppSettings.ThemeMode.values()){
                for(int[] size:new int[][]{{900,620},{1100,720},{1353,729}}){
                    SwingUtilities.invokeAndWait(()->{
                        AppSettings.setThemeMode(theme);
                        frame.setContentPane(new SettingsScreen(()->{}));
                        frame.setSize(size[0],size[1]);frame.setVisible(true);frame.validate();
                    });
                    // Let resize/UI delegate events run before measuring and capturing.
                    SwingUtilities.invokeAndWait(()->{
                        SettingsScreen screen=(SettingsScreen)frame.getContentPane();
                        JScrollPane scroll=find(screen,JScrollPane.class,null);
                        JSlider music=find(screen,VolumeSlider.class,"Music volume");
                        check(scroll.getViewport().getView().getWidth()==scroll.getViewport().getWidth(),"Viewport width tracks minimum/normal/large size");
                        check(!scroll.getHorizontalScrollBar().isVisible(),"No horizontal scrollbar");
                        check(music.getWidth()>100&&music.getHeight()>0&&music.isFocusable(),"Music slider laid out and keyboard focusable");
                        AbstractButton reset=find(screen,RoundedButton.class,"RESET DEFAULTS");
                        Rectangle footer=SwingUtilities.convertRectangle(reset.getParent(),reset.getBounds(),screen);
                        check(footer.y+footer.height<=screen.getHeight(),"Reset footer remains pinned inside window");
                        checkLabels(screen);
                        Rectangle musicBounds=SwingUtilities.convertRectangle(music.getParent(),music.getBounds(),scroll.getViewport().getView());
                        scroll.getViewport().setViewPosition(new Point(0,Math.max(0,musicBounds.y-160)));
                        String capture=System.getProperty("javajolt.settingsCapture");
                        if(capture!=null){
                            try{
                                var folder=java.nio.file.Path.of(capture);java.nio.file.Files.createDirectories(folder);
                                var picture=new java.awt.image.BufferedImage(screen.getWidth(),screen.getHeight(),java.awt.image.BufferedImage.TYPE_INT_RGB);
                                Graphics2D graphics=picture.createGraphics();screen.printAll(graphics);graphics.dispose();
                                javax.imageio.ImageIO.write(picture,"png",folder.resolve("settings-"+theme.name().toLowerCase()+"-"+size[0]+".png").toFile());
                            }catch(java.io.IOException e){throw new AssertionError(e);}
                        }
                    });
                }
            }
        }finally{SwingUtilities.invokeAndWait(frame::dispose);}
    }
    private static void checkLabels(Component component){
        if(component instanceof JLabel label&&label.getText()!=null&&!label.getText().startsWith("<html>")){
            check(label.getWidth()>=label.getPreferredSize().width,"Unclipped settings label: "+label.getText());
        }
        if(component instanceof Container parent)for(Component child:parent.getComponents())checkLabels(child);
    }
    private static <T> T find(Component c,Class<T> type,String text){
        boolean matches=text==null
                ||(c instanceof AbstractButton b&&text.equals(b.getText()))
                ||(c instanceof JSlider slider&&text.equals(slider.getAccessibleContext().getAccessibleName()));
        if(type.isInstance(c)&&matches)return type.cast(c);
        if(c instanceof Container p)for(Component a:p.getComponents()){T found=find(a,type,text);if(found!=null)return found;}
        return null;
    }
}

package your.zsimolabs.iat;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.SharedPreferences.OnSharedPreferenceChangeListener;
import android.os.Build;
import android.os.Bundle;
import android.preference.CheckBoxPreference;
import android.preference.ListPreference;
import android.preference.PreferenceActivity;
import android.preference.PreferenceCategory;
import android.preference.PreferenceManager;

public class Settings extends PreferenceActivity implements OnSharedPreferenceChangeListener{
	PreferenceCategory screen;
	ListPreference screen_orientation, modalita_interazione;
	CheckBoxPreference visualizza_contatore, visualizz_prog, opzioni_ricerca, haptic_feedback;
	boolean xoom =false;
	@Override
	protected void onCreate(Bundle savedInstanceState) {		
		super.onCreate(savedInstanceState);
		addPreferencesFromResource(R.xml.settings);	
		
		SharedPreferences shared_preference = PreferenceManager.getDefaultSharedPreferences(this);
		shared_preference.registerOnSharedPreferenceChangeListener(this);
		
		modalita_interazione = (ListPreference)findPreference(getString(R.string.KEY_MODALITA_INTERAZIONE));
		screen_orientation = (ListPreference)findPreference(getString(R.string.KEY_SCREEN_ORIENTATION));
		screen = (PreferenceCategory)findPreference(getString(R.string.KEY_SCREEN));
		screen.removePreference(screen_orientation);
		visualizza_contatore = (CheckBoxPreference)findPreference(getString(R.string.KEY_VISUALIZZA_CONTATORE));
		visualizz_prog = (CheckBoxPreference)findPreference(getString(R.string.KEY_PROGRESSION));
		opzioni_ricerca = (CheckBoxPreference)findPreference(getString(R.string.KEY_OPZIONI_RICERCA));
		haptic_feedback = (CheckBoxPreference)findPreference(getString(R.string.KEY_FEEDBACK_APTICO));
		
		if (android.os.Build.VERSION.SDK_INT > 11){
			visualizza_contatore.setTitle(R.string.visualizza_contatore_ext);
		}
		if	(Build.MODEL.equalsIgnoreCase("MZ601"))		{
			screen.removePreference(haptic_feedback);
			xoom = true;
		}
		
			if(shared_preference.getString(getString(R.string.KEY_MODALITA_INTERAZIONE), 
					getString(R.string.buttons_mode)).equalsIgnoreCase(getString(R.string.buttons_mode))){
				modalita_interazione.setSummary(getString(R.string.attualmente_impostato)+getString(R.string.buttons_mode));
			}
			else{
				modalita_interazione.setSummary(getString(R.string.attualmente_impostato)+getString(R.string.half_screen_mode));						
			}
			
			if (shared_preference.getBoolean(getString(R.string.KEY_OPZIONI_RICERCA), false)){				
				screen.addPreference(visualizz_prog);
				screen.addPreference(visualizza_contatore);
				if	(!xoom){
				screen.addPreference(haptic_feedback);
				}
			}
			else{				
				screen.removePreference(visualizz_prog);
				screen.removePreference(visualizza_contatore);
				screen.removePreference(haptic_feedback);
			}	
		
	}
	
	
	@Override
	public void onSharedPreferenceChanged(SharedPreferences sharedPreferences,
			String key) {
		if (key.equalsIgnoreCase(getString(R.string.KEY_MODALITA_INTERAZIONE))){
			if(sharedPreferences.getString(getString(R.string.KEY_MODALITA_INTERAZIONE), 
					getString(R.string.buttons_mode)).equalsIgnoreCase(getString(R.string.buttons_mode))){
				modalita_interazione.setSummary(getString(R.string.attualmente_impostato)+getString(R.string.buttons_mode));
			}
			else{
				modalita_interazione.setSummary(getString(R.string.attualmente_impostato)+getString(R.string.half_screen_mode));
			}
		}
		
		if (key.equalsIgnoreCase(getString(R.string.KEY_OPZIONI_RICERCA))){
			if(sharedPreferences.getBoolean(getString(R.string.KEY_OPZIONI_RICERCA), false)){				
				screen.addPreference(visualizz_prog);
				screen.addPreference(visualizza_contatore);
				if	(!xoom){
				screen.addPreference(haptic_feedback);
				}
			}
			else{
				screen.removePreference(visualizz_prog);
				screen.removePreference(visualizza_contatore);
				screen.removePreference(haptic_feedback);			
			}
		}
	}
	

}

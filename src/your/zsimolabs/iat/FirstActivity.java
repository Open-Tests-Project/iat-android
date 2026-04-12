package your.zsimolabs.iat;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.SharedPreferences.OnSharedPreferenceChangeListener;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Vibrator;
import android.preference.PreferenceManager;
import android.util.Log;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.Surface;
import android.view.View;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RelativeLayout;
import android.widget.TextView;

//adb logcat -s iat

public class FirstActivity extends Activity implements OnSharedPreferenceChangeListener {
	EditText editText;
	Button start;
	TextView titolo;
	RelativeLayout sfondo;
	static boolean portrait;
	static final int DIALOG_ID_INFO = 1;
	WebView webview;
	String identificativo ="";
	static String IDENT = null; 
	static final int REVERSE_LANDSCAPE = 40;
	static final int REVERSE_PORTRAIT = 30;
	static final int PORTRAIT = 10;
	static final int LANDSCAPE = 20;
	static int orientamento;
	static final int REQUEST_CODE = 2;
	SharedPreferences shared_preference;
	boolean haptic_feedback;
	Vibrator vibrator;
	static boolean finito;
//	static boolean finito=false;

	private void __setOrientation(){
		if (android.os.Build.VERSION.SDK_INT < 8) {
			if (FirstActivity.portrait) {
				setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
			} else {
				setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
			}
		} 
		else /*if (android.os.Build.VERSION.SDK_INT >10//se è honeycomb
						|| android.os.Build.VERSION.SDK_INT < 14)*/{
			
//			Log.d("iat", ""+FirstActivity.orientamento);
			if (FirstActivity.orientamento == FirstActivity.REVERSE_LANDSCAPE) {
//				Log.d("iat", "FirstActivity.REVERSE_LANDSCAPE");
				setRequestedOrientation(8);
			} 
			else if (FirstActivity.orientamento == FirstActivity.PORTRAIT) {
				setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
			}
			else if (FirstActivity.orientamento == FirstActivity.LANDSCAPE){
				Log.d("iat", "FirstActivity.LANDSCAPE");
				setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
			}
			else if (FirstActivity.orientamento == FirstActivity.REVERSE_PORTRAIT) {
				Log.d("iat", "FirstActivity.REVERSE_PORTRAIT");
				setRequestedOrientation(9);
			}					
			else{

			}
		}

		
	}
	
	
	@Override
	protected void onCreate(Bundle savedInstanceState) {
//		forse non serve più
		getIntent().setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
		super.onCreate(savedInstanceState);
		setContentView(R.layout.first_activity);
		
		SharedPreferences prefs_activity = PreferenceManager.getDefaultSharedPreferences(this);
		prefs_activity.registerOnSharedPreferenceChangeListener(this);		
		
		IDENT = getPackageName()+".identificativo";
		shared_preference = PreferenceManager.getDefaultSharedPreferences(this);
		vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);	
		if (shared_preference.getBoolean(getString(R.string.KEY_FEEDBACK_APTICO), false)){
			haptic_feedback = true;
		}
		else{
			haptic_feedback = false;
		}
	
//		getIntent().setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);		
//		getIntent().addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK);		
	
		webview = (WebView)findViewById(R.id.webview);
		editText = (EditText) findViewById(R.id.edit_text_partecipant_name);
		start = (Button) findViewById(R.id.button_start);
		sfondo = (RelativeLayout)findViewById(R.id.relative_layout_sfondo);
//		sfondo.setBackgroundColor(Color.parseColor("#669900"));	
//		sfondo.setBackgroundColor(Color.argb(150, 102, 153, 0));
		titolo = (TextView)findViewById(R.id.text_view_titolo);
//		titolo.setBackgroundColor(Color.parseColor("#0099CC"));		
		
//		if(android.os.Build.VERSION.SDK_INT !=11&&android.os.Build.VERSION.SDK_INT !=12&&
//		android.os.Build.VERSION.SDK_INT !=13){
//		titolo.setBackgroundColor(Color.argb(150, 0, 153, 204));
			titolo.setBackgroundColor(Color.rgb(3, 112, 132));//come l'icona
//		}

		if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.FROYO) {
			
			if (getWindow().getWindowManager().getDefaultDisplay().getRotation() == Surface.ROTATION_0) {
				Log.d("iat", "getRotation(): Surface.ROTATION_0");
//				if (getWindow().getWindowManager().getDefaultDisplay().getOrientation() == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
				if (getWindow().getWindowManager().getDefaultDisplay().getWidth() <
						getWindow().getWindowManager().getDefaultDisplay().getHeight()) {
					// Smartphone (rotation_0 default è portrait)
					Log.d("iat", "smartphone getOrientation(): PORTRAIT");
					orientamento = PORTRAIT;
				}
				else {
					// Tablet (rotation_0  default è landscape)
					Log.d("iat", "tablet getOrientation(): LANDSCAPE");
					orientamento = LANDSCAPE;
				}
			} 
			
			else if (getWindow().getWindowManager().getDefaultDisplay().getRotation() == Surface.ROTATION_180) {			
				Log.d("iat", "Surface.ROTATION_180");
				
				if (getWindow().getWindowManager().getDefaultDisplay().getWidth() <
								getWindow().getWindowManager().getDefaultDisplay().getHeight()) {
					Log.d("iat", "smartphone reverse portrait");
					orientamento = REVERSE_PORTRAIT;
				}
				else {
					
					
					Log.d("iat", "tablet reverse landscape");
					orientamento = REVERSE_LANDSCAPE;
				}
				
				
			}
			else if (getWindow().getWindowManager().getDefaultDisplay().getRotation() == Surface.ROTATION_90) {
				Log.d("iat", "Surface.ROTATION_90");
//				if (getWindow().getWindowManager().getDefaultDisplay().getOrientation() == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE) {
				if (getWindow().getWindowManager().getDefaultDisplay().getWidth() >
						getWindow().getWindowManager().getDefaultDisplay().getHeight()) {
					Log.d("iat", "smartphone getOrientation(): LANDSCAPE");
					orientamento =LANDSCAPE;
				}
				else {
					Log.d("iat", "tablet getOrientation(): LANDSCAPE ) -> REVERSE_PORTRAIT");
					orientamento = REVERSE_PORTRAIT;
				}
				
			}
			
			else if (getWindow().getWindowManager().getDefaultDisplay().getRotation() == Surface.ROTATION_270) {
				if (getWindow().getWindowManager().getDefaultDisplay().getWidth() <
						getWindow().getWindowManager().getDefaultDisplay().getHeight()) {

					
					Log.d("iat", "tablet Surface.ROTATION_270");
					orientamento = PORTRAIT;
				}
				else {
					Log.d("iat", "smartphone Surface.ROTATION_270");
					orientamento = REVERSE_LANDSCAPE;
				}
			}
			
		} 	
		
		
		else {// per sistemi operativi precedenti a 2.2: getOrientation al
				// posto di getRotation
			if (getWindow().getWindowManager().getDefaultDisplay().getOrientation() == Surface.ROTATION_0
					|| getWindow().getWindowManager().getDefaultDisplay().getOrientation() == Surface.ROTATION_180) {
				portrait = true;
			} else {
				portrait = false;
			}
		}
		if (android.os.Build.VERSION.SDK_INT ==11||android.os.Build.VERSION.SDK_INT ==12||
				android.os.Build.VERSION.SDK_INT ==13){
			if (getWindow().getWindowManager().getDefaultDisplay().getRotation() == Surface.ROTATION_0) {
				orientamento = LANDSCAPE;
//				orientamento = FirstActivity.orientamento;
			} 
			else if (getWindow().getWindowManager().getDefaultDisplay().getRotation() == Surface.ROTATION_180) {						
				orientamento = REVERSE_LANDSCAPE;
//				orientamento = FirstActivity.orientamento;
			}
			else if (getWindow().getWindowManager().getDefaultDisplay().getRotation() == Surface.ROTATION_90){
				orientamento = REVERSE_PORTRAIT;
//				orientamento = FirstActivity.orientamento;
			}
			else{
				orientamento = PORTRAIT;
//				orientamento = FirstActivity.orientamento;
			}
		}

//		Log.d("iat",""+(getWindow().getWindowManager().getDefaultDisplay().getRotation() == Surface.ROTATION_0));
//		if (!editText.getText().toString().equalsIgnoreCase("")){
//		Toast.makeText(getApplicationContext(), getPackageName()+"\n"+getPackageResourcePath(), Toast.LENGTH_LONG).show();
//		}		
		
		__setOrientation();

		start.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				if (haptic_feedback){
					vibrator.vibrate(30);
				}
				identificativo = editText.getText().toString();	
				Intent intent = new Intent(getApplicationContext(),IATActivity.class);
				intent.putExtra(IDENT, identificativo);
//				startActivity(intent);
				startActivityForResult(intent, REQUEST_CODE);
			}
		});
	}
	
	@Override
	protected void onActivityResult(int requestCode, int resultCode, Intent data) {
		// TODO Auto-generated method stub
		super.onActivityResult(requestCode, resultCode, data);
		if (resultCode == Activity.RESULT_OK || finito){
		System.out.println(">>> onactivityresult");
		finish();
		}

	}
	
//@Override
//public void onConfigurationChanged(Configuration newConfig) {
//	// TODO Auto-generated method stub
//	super.onConfigurationChanged(newConfig);
//	
//	Log.d("iat", "onConfigurationChanged");
//}
	
	@Override
	public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
		if (prefs.getBoolean(getString(R.string.KEY_FEEDBACK_APTICO), false)){
			haptic_feedback = true;
		}
		else{
			haptic_feedback = false;
		}

	}	
	
	@Override
	public boolean onCreateOptionsMenu(Menu menu) {
		super.onCreateOptionsMenu(menu);
		MenuInflater menu_inflater = getMenuInflater();
		menu_inflater.inflate(R.menu.menu, menu);
		return true;
	}

	@Override
	public boolean onOptionsItemSelected(MenuItem item) {
		switch (item.getItemId()) {
		case R.id.exit:
			finish();
			return true;

		case R.id.settings:
			Intent setting_intent = new Intent(this, Settings.class);
			startActivity(setting_intent);
			return true;

		case R.id.info:		
			Intent i = new Intent(getApplicationContext(), DialogInfo.class);
			i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
			startActivity(i);
			return true;

		default:
			return super.onOptionsItemSelected(item);
		}
	}
	

}

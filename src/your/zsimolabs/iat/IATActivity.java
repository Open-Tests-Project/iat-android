package your.zsimolabs.iat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Message;
import android.os.Vibrator;
import android.preference.PreferenceManager;
import android.text.Html;
import android.text.util.Linkify;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class IATActivity extends Activity {
	static final int _20 = 20;
	static final int _40 = 40;
	static final int ITEM_RANDOM_LONG = 10;
	static final int ITEM_RANDOM_LONG_BLOOCO3e6 = 5;
	static final int ITEM_DATI_LONG = 8;
	static String LABEL_CAT1 = null;
	static String LABEL_CAT2 = null;
	static String LABEL_CAT3 = null;
	static String LABEL_CAT4 = null;
	static String maschi;
	static String femmine;
	static String carriera;
	static String famiglia;
	static String spiega1_string="";
	static String spiega2_string="";
	static String spiega3_string="";
	static String spiega4_string="";
	static String spiega5_string="";
	static String spiega6_string="";
	static String spiega7_string="";		

	static final int SPIEGA1 = 1;
	static final int BLOCCO1 = 2;
	static final int SPIEGA2 = 3;
	static final int BLOCCO2 = 4;
	static final int SPIEGA3 = 5;
	static final int BLOCCO3 = 6;
	static final int SPIEGA4 = 7;
	static final int BLOCCO4 = 8;
	static final int SPIEGA5 = 9;
	static final int BLOCCO5 = 10;
	static final int SPIEGA6 = 11;
	static final int BLOCCO6 = 12;
	static final int SPIEGA7 = 13;
	static final int BLOCCO7 = 14;

	static final int BOTTONE_SX = 15;
	static final int BOTTONE_DX = 16;

	static final int CATEGORIA1 = 17;
	static final int MASCHI = CATEGORIA1;
	static final int CATEGORIA2 = 18;
	static final int FEMMINE = CATEGORIA2;
	static final int CATEGORIA3 = 19;
	static final int CARRIERA = CATEGORIA3;
	static final int CATEGORIA4 = 20;
	static final int FAMIGLIA = CATEGORIA4;
	static final int CATEGORIA5 = 21;
	static final int MASCHI_CARRIERA = CATEGORIA5;
	static final int CATEGORIA6 = 22;
	static final int MASCHI_FAMIGLIA = CATEGORIA6;
	static final int CATEGORIA7 = 23;
	static final int FEMMINE_CARRIERA = CATEGORIA7;
	static final int CATEGORIA8 = 24;
	static final int FEMMINE_FAMIGLIA = CATEGORIA8;
	static final int BUTTONS_MODE = 25;
	static final int HALF_SCREEN_MODE = 26;
	static final int DIALOG_SICURO_USCIRE = 27;
	static String IDENT = null; 
	static String identificativo_nome;

	TextView textLeft1, textLeft2, textAndLeft, textRight1, textRight2,
			textAndRight, item, spiega, tv_sequenza, tv_contatore;
	Button buttonSX;
	Button buttonDX, exit;
	View SX_view, DX_view;
	static String[] CATEGORIA_ARRAY1, CATEGORIA_ARRAY2, CATEGORIA_ARRAY3,
			CATEGORIA_ARRAY4 = null;
	LinearLayout linearLayoutScroll, linear_layout_partebassa;;
	ScrollView scroll_view;
	View viewUp, viewDown, xRosso;
	static int tappe = SPIEGA1;// poi rimettere SPIEGA1
	Random random;
	ArrayList<String> male = new ArrayList<String>();
	ArrayList<String> female = new ArrayList<String>();
	ArrayList<String> career = new ArrayList<String>();
	ArrayList<String> family = new ArrayList<String>();
	static int conta_item = 0;
	static boolean errorSx, errorDx;
	Thread thread;
	Handler handler;
	static String[] mem_cat = new String[4];
	static int categoria; // la variabile che di volta in volta mi dice quale
							// categoria è a SX
	Blocco blocco;
	static ArrayList<Long> inizio_visualizzione = new ArrayList<Long>();
	static ArrayList<Long> click = new ArrayList<Long>();
	static int c =0;
	ArrayList<Long> latenza_totale = new ArrayList<Long>();
	ArrayList<Long> inizio_stage3 = new ArrayList<Long>();
	ArrayList<Long> fine_stage3 = new ArrayList<Long>();
	ArrayList<Long> latenza_stage3 = new ArrayList<Long>();
	ArrayList<Long> inizio_stage4 = new ArrayList<Long>();
	ArrayList<Long> fine_stage4 = new ArrayList<Long>();
	ArrayList<Long> latenza_stage4 = new ArrayList<Long>();
	ArrayList<Long> inizio_stage6 = new ArrayList<Long>();
	ArrayList<Long> fine_stage6 = new ArrayList<Long>();
	ArrayList<Long> latenza_stage6 = new ArrayList<Long>();
	ArrayList<Long> inizio_stage7 = new ArrayList<Long>();
	ArrayList<Long> fine_stage7 = new ArrayList<Long>();
	ArrayList<Long> latenza_stage7 = new ArrayList<Long>();
	ArrayList<Long> latenzaProva3 = new ArrayList<Long>();
	ArrayList<Long> latenzaProva4 = new ArrayList<Long>();
	ArrayList<Long> latenzaProva6 = new ArrayList<Long>();
	ArrayList<Long> latenzaProva7 = new ArrayList<Long>();
	ArrayList<Long> latenzaProva3_6 = new ArrayList<Long>();
	ArrayList<Long> latenzaProva4_7 = new ArrayList<Long>();
	DataSet data_stage3_6 = new DataSet();
	DataSet data_stage4_7 = new DataSet();
	DataSet data_stage3 = new DataSet();
	DataSet data_stage4 = new DataSet();
	DataSet data_stage6 = new DataSet();
	DataSet data_stage7 = new DataSet();
	double sd_3_6;
	double sd_4_7;
	double media3, media4, media6, media7, media7_4, media6_3, d3_6, d4_7, D;
	int countRicorsivo, modalita_interazione;
	SharedPreferences shared_preference;
	boolean visualizz_tv_contatore, visualizza_tv_seq;
	boolean  preso_inizio_tempo = true;
	boolean controllo = true;
	static boolean nuovo_testo = false; 
	static long tempo1;
	static long tempo2;
	Vibrator vibrator ;
	boolean haptic_feedback;
	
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
//				if (getWindow().getWindowManager().getDefaultDisplay().getRotation() == Surface.ROTATION_0) {
//					setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
//				} 
//				else if (getWindow().getWindowManager().getDefaultDisplay().getRotation() == Surface.ROTATION_180) {						
//					setRequestedOrientation(9);//reverse portrait
//				}
//				else if (getWindow().getWindowManager().getDefaultDisplay().getRotation() == Surface.ROTATION_90){
//					setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
//				}
//				else{
//					setRequestedOrientation(8);//reverse landscape
//				}
			}
		}
//		else{
//			if (FirstActivity.orientamento == FirstActivity.REVERSE_LANDSCAPE) {
//				setRequestedOrientation(8);
//			} 
//			else if (FirstActivity.orientamento == FirstActivity.PORTRAIT) {
//				setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
//			}
//			else if (FirstActivity.orientamento == FirstActivity.LANDSCAPE){
//				setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
//			}
//			else{
//				setRequestedOrientation(9);
//			}		
//		}
		
		
	}

	private void __togliSpiega() {
		item.setVisibility(TextView.VISIBLE);
		if (visualizz_tv_contatore){
		tv_contatore.setVisibility(TextView.VISIBLE);
		}
		if (modalita_interazione == HALF_SCREEN_MODE){
			SX_view.setVisibility(View.VISIBLE);
			DX_view.setVisibility(View.VISIBLE);
			linear_layout_partebassa.setVisibility(LinearLayout.GONE);
		}
		linearLayoutScroll.setVisibility(LinearLayout.GONE);	
		viewUp.setVisibility(View.INVISIBLE);
		viewDown.setVisibility(View.INVISIBLE);
	}

	private void __mettiSpiega(int numero_spiega, String tappa,
			String testo_spiega) {
		SX_view.setVisibility(View.INVISIBLE);
		DX_view.setVisibility(View.INVISIBLE);
		linearLayoutScroll.setVisibility(LinearLayout.VISIBLE);
		viewUp.setVisibility(View.VISIBLE);
		viewDown.setVisibility(View.VISIBLE);
		linear_layout_partebassa.setVisibility(LinearLayout.VISIBLE);
		tv_sequenza.setText(tappa);
		if (visualizza_tv_seq){
			tv_sequenza.setVisibility(TextView.VISIBLE);
		}
		spiega.setText(testo_spiega);
		if (numero_spiega == SPIEGA1 || numero_spiega == SPIEGA5) {
			textAndLeft.setVisibility(TextView.GONE);
			textAndRight.setVisibility(TextView.GONE);
			textLeft2.setVisibility(TextView.GONE);
			textRight2.setVisibility(TextView.GONE);
			item.setVisibility(TextView.INVISIBLE);
			tv_contatore.setVisibility(TextView.INVISIBLE);
			textLeft1.setTextColor(Color.WHITE);
			textRight1.setTextColor(Color.WHITE);
		}
		if (numero_spiega == SPIEGA2) {
			textAndLeft.setVisibility(TextView.GONE);
			textAndRight.setVisibility(TextView.GONE);
			textLeft2.setVisibility(TextView.GONE);
			textRight2.setVisibility(TextView.GONE);
			item.setVisibility(TextView.INVISIBLE);
			tv_contatore.setVisibility(TextView.INVISIBLE);
			textLeft1.setTextColor(Color.GREEN);
			textRight1.setTextColor(Color.GREEN);
		}
		if (numero_spiega == SPIEGA3 || numero_spiega == SPIEGA4
				|| numero_spiega == SPIEGA6 || numero_spiega == SPIEGA7) {
			textAndLeft.setVisibility(TextView.VISIBLE);
			textAndRight.setVisibility(TextView.VISIBLE);
			textLeft2.setVisibility(TextView.VISIBLE);
			textRight2.setVisibility(TextView.VISIBLE);
			item.setVisibility(TextView.INVISIBLE);
			tv_contatore.setVisibility(TextView.INVISIBLE);
			textLeft1.setTextColor(Color.WHITE);
			textRight1.setTextColor(Color.WHITE);
			textLeft2.setTextColor(Color.GREEN);
			textRight2.setTextColor(Color.GREEN);
		}
	}
	private void __controllaModalitaInterazione(){
		shared_preference = PreferenceManager.getDefaultSharedPreferences(this);
		String mod_int;
		mod_int = shared_preference.getString(getString(R.string.KEY_MODALITA_INTERAZIONE),
				getString(R.string.buttons_mode));
		if (mod_int.equalsIgnoreCase(getString(R.string.buttons_mode))){
			modalita_interazione = BUTTONS_MODE;
			setContentView(R.layout.main1);
			spiega1_string = getString(R.string.spiega1);
			spiega2_string = getString(R.string.spiega2);
			spiega3_string = getString(R.string.spiega3);
			spiega4_string = getString(R.string.spiega4);
			spiega5_string = getString(R.string.spiega5);
			spiega6_string = getString(R.string.spiega6);
			spiega7_string = getString(R.string.spiega7);
		}
		else{
			modalita_interazione = HALF_SCREEN_MODE;
			setContentView(R.layout.main2);
			spiega1_string = getString(R.string.spiega1b);
			spiega2_string = getString(R.string.spiega2b);
			spiega3_string = getString(R.string.spiega3b);
			spiega4_string = getString(R.string.spiega4b);
			spiega5_string = getString(R.string.spiega5b);
			spiega6_string = getString(R.string.spiega6b);
			spiega7_string = getString(R.string.spiega7b);
		}		
	}
	private void __init() {		
		RelativeLayout rl = (RelativeLayout)findViewById(R.id.rl_etichette);
////		rl.setBackgroundColor(Color.argb(150, 0, 153, 204));
		rl.setBackgroundColor(Color.rgb(3, 112, 132));
		LABEL_CAT1 = getResources().getString(R.string.male);
		LABEL_CAT2 = getResources().getString(R.string.female);
		LABEL_CAT3 = getResources().getString(R.string.career);
		LABEL_CAT4 = getResources().getString(R.string.family);
		maschi = LABEL_CAT1;
		femmine = LABEL_CAT2;
		carriera = LABEL_CAT3;
		famiglia = LABEL_CAT4;
		CATEGORIA_ARRAY1 = getResources().getStringArray(R.array.male);
		CATEGORIA_ARRAY2 = getResources().getStringArray(R.array.female);
		CATEGORIA_ARRAY3 = getResources().getStringArray(R.array.career);
		CATEGORIA_ARRAY4 = getResources().getStringArray(R.array.family);
		for (int i = 0; i < CATEGORIA_ARRAY1.length; i++) {
			male.add(CATEGORIA_ARRAY1[i]);
			female.add(CATEGORIA_ARRAY2[i]);
			career.add(CATEGORIA_ARRAY3[i]);
			family.add(CATEGORIA_ARRAY4[i]);
		}
		scroll_view = (ScrollView)findViewById(R.id.scrollView);
		textLeft1 = (TextView) findViewById(R.id.textLeft1);
		textLeft2 = (TextView) findViewById(R.id.textLeft2);
		textAndLeft = (TextView) findViewById(R.id.textAndLeft);
		textRight1 = (TextView) findViewById(R.id.textRight1);
		textRight2 = (TextView) findViewById(R.id.textRight2);
		textAndRight = (TextView) findViewById(R.id.textAndRight);
		buttonDX = (Button) findViewById(R.id.buttonDx);
		buttonSX = (Button) findViewById(R.id.buttonSX);
		exit = (Button) findViewById(R.id.button_exit);
		linearLayoutScroll = (LinearLayout) findViewById(R.id.linearLayoutScroll);
		linear_layout_partebassa = (LinearLayout) findViewById(R.id.linear_layout_partebassa);
		viewUp = (View) findViewById(R.id.viewup);
		viewDown = (View) findViewById(R.id.viewdown);
		random = new Random();
		item = (TextView) findViewById(R.id.textViewItem);
		xRosso = (View) findViewById(R.id.viewXrosso);
		spiega = (TextView) findViewById(R.id.spiega);
		tv_sequenza = (TextView) findViewById(R.id.text_view_sequenza);
		tv_contatore = (TextView) findViewById(R.id.text_view_contatore);
		SX_view = (View)findViewById(R.id.view_SX);
		DX_view = (View)findViewById(R.id.view_DX);
		SX_view.setVisibility(View.INVISIBLE);
		DX_view.setVisibility(View.INVISIBLE);
		visualizza_tv_seq = shared_preference.getBoolean(getString(R.string.KEY_PROGRESSION), true);
		visualizz_tv_contatore = shared_preference.getBoolean(getString(R.string.KEY_VISUALIZZA_CONTATORE), false);
		if (visualizza_tv_seq){
			tv_sequenza.setVisibility(TextView.VISIBLE);
		}
		else{
			tv_sequenza.setVisibility(TextView.INVISIBLE);
		}				
		if (visualizz_tv_contatore){
			tv_contatore.setVisibility(TextView.VISIBLE);
		}
		else{
			tv_contatore.setVisibility(TextView.INVISIBLE);
		}				
		vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);	
		if (shared_preference.getBoolean(getString(R.string.KEY_FEEDBACK_APTICO), false)){
			haptic_feedback = true;			
		}
		else{
			haptic_feedback = false;
		}
	}

	private void __stopThread() {
		if (thread != null) {
			thread.stopThread();
			thread = null;
		}
	}

	private void __setText() {
		// poi rimetti l'if
		// if (tappe == BLOCCO3 || tappe == BLOCCO4 || tappe == BLOCCO6 || tappe
		// == BLOCCO7){
		// click.add(System.currentTimeMillis());
		// }
		item.setText("");
//		c = 0;
		if (thread != null) {
			thread.stopThread();
			thread = null;
		}
		if (thread == null) {
			thread = new Thread(handler);
			thread.mystart();
		}
	}
	
	private void __fineBlocco(String [] array1, String [] array2, String [] array3, String [] array4, int dimensione_blocco,
			int qualeBlocco, int qualeSpiega, String tappa, String testoSpiega){
			if (conta_item == blocco.getDimensioneTrial()){
				blocco = new Blocco(array1,array2, array3, array4, dimensione_blocco, qualeBlocco);
				__mettiSpiega(qualeSpiega, tappa, testoSpiega);
				tappe++;
				conta_item = 0;
			}
	}

	private void __settaColoreItem() {
		if (family.contains(blocco.getTrial().get(conta_item))
				|| career.contains(blocco.getTrial().get(conta_item))) {
			item.setTextColor(Color.GREEN);
		}
		if (male.contains(blocco.getTrial().get(conta_item))
				|| female.contains(blocco.getTrial().get(conta_item))) {
			item.setTextColor(Color.WHITE);
		}
	}

	 private void __azzera(){
	 tappe = SPIEGA1;
	 conta_item = 0;
	 errorSx = false;
	 errorDx = false;
	 categoria=0;
	 blocco = null;
	 thread = null;
	 }
	private void __fine() {
//		inizio_stage7.remove(inizio_stage7.size() - 1);
		// ottengo le 4 latenze separate
		__tolgoLatenzaOltre1000(latenza_stage3, inizio_stage3, fine_stage3);
		__tolgoLatenzaOltre1000(latenza_stage4, inizio_stage4, fine_stage4);
		__tolgoLatenzaOltre1000(latenza_stage6, inizio_stage6, fine_stage6);
		__tolgoLatenzaOltre1000(latenza_stage7, inizio_stage7, fine_stage7);
		// metto insieme tutte le latenze > 1000 millisec in un unico array per
		// calcolarne la media e per validare la prova
		for (int i = 0; i < latenza_stage3.size(); i++) {
			latenza_totale.add(latenza_stage3.get(i));
		}
		for (int i = 0; i < latenza_stage4.size(); i++) {
			latenza_totale.add(latenza_stage4.get(i));
		}
		for (int i = 0; i < latenza_stage6.size(); i++) {
			latenza_totale.add(latenza_stage6.get(i));
		}
		for (int i = 0; i < latenza_stage7.size(); i++) {
			latenza_totale.add(latenza_stage7.get(i));
		}
		// verifico che la prova sia valida e proseguo i calcoli
		if (__provaValida(latenza_totale)) {
			for (int i = 0; i < latenza_stage3.size(); i++) {
				data_stage3_6.setAddValue(latenza_stage3.get(i));
				data_stage3.setAddValue(latenza_stage3.get(i));
			}
			for (int i = 0; i < latenza_stage6.size(); i++) {
				data_stage3_6.setAddValue(latenza_stage6.get(i));
				data_stage6.setAddValue(latenza_stage6.get(i));
			}
			for (int i = 0; i < latenza_stage4.size(); i++) {
				data_stage4_7.setAddValue(latenza_stage4.get(i));
				data_stage4.setAddValue(latenza_stage4.get(i));
			}
			for (int i = 0; i < latenza_stage7.size(); i++) {
				data_stage4_7.setAddValue(latenza_stage7.get(i));
				data_stage7.setAddValue(latenza_stage7.get(i));
			}
			sd_3_6 = data_stage3_6.getDeviazioneStandard();
			sd_4_7 = data_stage4_7.getDeviazioneStandard();
//###
			ArrayList<Long> latenza3_6 = new ArrayList<Long>();
			ArrayList<Long> latenza4_7 = new ArrayList<Long>();
			for (int i =0; i < latenza_stage3.size(); i ++){
				latenza3_6.add(latenza_stage3.get(i));
				latenza3_6.add(latenza_stage6.get(i));
				latenza4_7.add(latenza_stage4.get(i));
				latenza4_7.add(latenza_stage7.get(i));
			}
//			sd_3_6 = data_stage3.getDeviazioneStandard2(latenza3_6);
//			sd_4_7 = data_stage3.getDeviazioneStandard2(latenza4_7);
			sd_3_6 = data_stage3.getMYDeviazioneStandard(latenza3_6);
			sd_4_7 = data_stage3.getMYDeviazioneStandard(latenza4_7);
//###			
			media3 = data_stage3.getMedia();
			media4 = data_stage4.getMedia();
			media6 = data_stage6.getMedia();
			media7 = data_stage7.getMedia();
			media6_3 = media6 - media3;
			media7_4 = media7 - media4;
			// calcolo il valore assoluto
			// media6_3 = Math.abs(media6_3);
			// media7_4 = Math.abs(media7_4);
			d3_6 = media6_3 / sd_3_6;
			d4_7 = media7_4 / sd_4_7;
			D = (d3_6 + d4_7) / 2;
			__formattazioneFine();
			textLeft1.setText("D: " + D+
					"\ndevizione standard: "+data_stage3.getDeviazioneStandard2(latenza3_6)+
					"\nmia devizione: "+sd_3_6);
			textLeft1.setText(getString(R.string.testofinale1)+D+" (arrontondato: "+__arrotonda(D, 3)+")"+
					getString(R.string.testofinale2));
		} else {
			__formattazioneFine();
			textLeft1
					.setText("Prova non valida: più del 10% dei trials hanno una durata < 300 millisec");
		}
//		thread.stopThread();
	}
	private void __fine2() {
//		 elimino eventuali latenze oltre i 1000//
//		latenzaProva3= __tolgoLatenzaOltre1000(latenzaProva3);
//		latenzaProva4= __tolgoLatenzaOltre1000(latenzaProva4);
//		latenzaProva6= __tolgoLatenzaOltre1000(latenzaProva6);
//		latenzaProva7= __tolgoLatenzaOltre1000(latenzaProva7);
		// metto insieme tutte le latenze > 1000 millisec in un unico array per
		// calcolarne la media e per validare la prova
		for (int i = 0; i < latenzaProva3.size(); i++) {
			latenza_totale.add(latenzaProva3.get(i));
		}
		for (int i = 0; i < latenzaProva4.size(); i++) {
			latenza_totale.add(latenzaProva4.get(i));
		}
		for (int i = 0; i < latenzaProva6.size(); i++) {
			latenza_totale.add(latenzaProva6.get(i));
		}
		for (int i = 0; i < latenzaProva7.size(); i++) {
			latenza_totale.add(latenzaProva7.get(i));
		}
		// verifico che la prova sia valida e proseguo i calcoli
		if (__provaValida(latenza_totale)) {
			for (int i = 0; i < latenzaProva3.size(); i++) {
				latenzaProva3_6.add(latenzaProva3.get(i));
			}
			for (int i = 0; i < latenzaProva6.size(); i++) {
				latenzaProva3_6.add(latenzaProva6.get(i));
			}
			for (int i = 0; i < latenzaProva4.size(); i++) {
				latenzaProva4_7.add(latenzaProva4.get(i));
			}
			for (int i = 0; i < latenzaProva7.size(); i++) {
				latenzaProva4_7.add(latenzaProva7.get(i));
			}
//			sd_3_6 = data_stage3_6.getDeviazioneStandard();
//			sd_4_7 = data_stage4_7.getDeviazioneStandard();
//###
//			ArrayList<Long> latenza3_6 = new ArrayList<Long>();
//			ArrayList<Long> latenza4_7 = new ArrayList<Long>();
//			for (int i =0; i < latenza_stage3.size(); i ++){
//				latenza3_6.add(latenza_stage3.get(i));
//				latenza3_6.add(latenza_stage6.get(i));
//				latenza4_7.add(latenza_stage4.get(i));
//				latenza4_7.add(latenza_stage7.get(i));
//			}
//			sd_3_6 = data_stage3.getDeviazioneStandard2(latenza3_6);
//			sd_4_7 = data_stage3.getDeviazioneStandard2(latenza4_7);
			sd_3_6 = data_stage3.getMYDeviazioneStandard(latenzaProva3_6);
			sd_4_7 = data_stage3.getMYDeviazioneStandard(latenzaProva4_7);
//###			
			media3 = data_stage3.getMedia(latenzaProva3);
			media4 = data_stage4.getMedia(latenzaProva4);
			media6 = data_stage6.getMedia(latenzaProva6);
			media7 = data_stage7.getMedia(latenzaProva7);
			media6_3 = media6 - media3;
			media7_4 = media7 - media4;
			// calcolo il valore assoluto
			// media6_3 = Math.abs(media6_3);
			// media7_4 = Math.abs(media7_4);
			d3_6 = media6_3 / sd_3_6;
			d4_7 = media7_4 / sd_4_7;
			D = (d3_6 + d4_7) / 2;
			__formattazioneFine();
//			textLeft1.setText("D: " + D+
//					"\ndevizione standard: "+data_stage3.getDeviazioneStandard2(latenzaProva3_6)+
//					"\nmia devizione: "+sd_3_6);
//			textLeft1.setText(getString(R.string.testofinale1)+D+" (arrontondato: "+__arrotonda(D, 3)+")"+
//					getString(R.string.testofinale2));
			if (identificativo_nome.equalsIgnoreCase("")){
				identificativo_nome = "unknown";
			}
			textLeft1.setText(getString(R.string.participant_name)+identificativo_nome
						+"\n"+"D:\n"+__arrotonda(D, 3));
		} else {
			__formattazioneFine();
			textLeft1
					.setText(getString(R.string.prova_non_valida));
		}
//		thread.stopThread();
	}
	
	private void __fine3() {
//		 elimino eventuali latenze oltre i 1000//
		__tolgoLatenzaOltre1000(latenzaProva3, inizio_stage3, fine_stage3);
		__tolgoLatenzaOltre1000(latenzaProva4, inizio_stage4, fine_stage4);
		__tolgoLatenzaOltre1000(latenzaProva6, inizio_stage6, fine_stage6);
		__tolgoLatenzaOltre1000(latenzaProva7, inizio_stage7, fine_stage7);
		for (int i = 0; i < latenzaProva3.size(); i++) {
			System.out.println(""+i+" "+ latenzaProva3.get(i));
		}
		for (int i = 0; i < latenzaProva4.size(); i++) {
			System.out.println(""+i+" "+ latenzaProva4.get(i));
		}
		for (int i = 0; i < latenzaProva6.size(); i++) {
			System.out.println(""+i+" "+ latenzaProva6.get(i));
		}
		for (int i = 0; i < latenzaProva7.size(); i++) {
			System.out.println(""+i+" "+ latenzaProva7.get(i));
		}
		// metto insieme tutte le latenze > 1000 millisec in un unico array per
		// calcolarne la media e per validare la prova
		for (int i = 0; i < latenzaProva3.size(); i++) {
			latenza_totale.add(latenzaProva3.get(i));
		}
		for (int i = 0; i < latenzaProva4.size(); i++) {
			latenza_totale.add(latenzaProva4.get(i));
		}
		for (int i = 0; i < latenzaProva6.size(); i++) {
			latenza_totale.add(latenzaProva6.get(i));
		}
		for (int i = 0; i < latenzaProva7.size(); i++) {
			latenza_totale.add(latenzaProva7.get(i));
		}
		// verifico che la prova sia valida e proseguo i calcoli
		if (__provaValida(latenza_totale)) {
			for (int i = 0; i < latenzaProva3.size(); i++) {
				latenzaProva3_6.add(latenzaProva3.get(i));
			}
			for (int i = 0; i < latenzaProva6.size(); i++) {
				latenzaProva3_6.add(latenzaProva6.get(i));
			}
			for (int i = 0; i < latenzaProva4.size(); i++) {
				latenzaProva4_7.add(latenzaProva4.get(i));
			}
			for (int i = 0; i < latenzaProva7.size(); i++) {
				latenzaProva4_7.add(latenzaProva7.get(i));
			}
			sd_3_6 = data_stage3.getMYDeviazioneStandard(latenzaProva3_6);
			sd_4_7 = data_stage3.getMYDeviazioneStandard(latenzaProva4_7);
			
			media3 = data_stage3.getMedia(latenzaProva3);
			media4 = data_stage4.getMedia(latenzaProva4);
			media6 = data_stage6.getMedia(latenzaProva6);
			media7 = data_stage7.getMedia(latenzaProva7);
			media6_3 = media6 - media3;
			media7_4 = media7 - media4;
			
			d3_6 = media6_3 / sd_3_6;
			d4_7 = media7_4 / sd_4_7;
			D = (d3_6 + d4_7) / 2;
			__formattazioneFine();
			if (identificativo_nome.equalsIgnoreCase("")){
				identificativo_nome = "unknown";
			}
//			textLeft1.setText(getString(R.string.participant_name)+identificativo_nome
//						+"\n"+"D:\n"+__arrotonda(D, 3));
			spiega.setText(getString(R.string.participant_name)+identificativo_nome
					+"\n"+__setTextFinale2(D));
		} else {
			__formattazioneFine();
			spiega.setText(getString(R.string.prova_non_valida));
		}
	}
	private void __fine4() {
//		 elimino eventuali latenze oltre i 1000//
		__tolgoLatenzaOltre1000(latenzaProva3);
		__tolgoLatenzaOltre1000(latenzaProva4);
		__tolgoLatenzaOltre1000(latenzaProva6);
		__tolgoLatenzaOltre1000(latenzaProva7);
		// metto insieme tutte le latenze > 1000 millisec in un unico array per
		// calcolarne la media e per validare la prova
		for (int i = 0; i < latenzaProva3.size(); i++) {
			latenza_totale.add(latenzaProva3.get(i));
		}
		for (int i = 0; i < latenzaProva4.size(); i++) {
			latenza_totale.add(latenzaProva4.get(i));
		}
		for (int i = 0; i < latenzaProva6.size(); i++) {
			latenza_totale.add(latenzaProva6.get(i));
		}
		for (int i = 0; i < latenzaProva7.size(); i++) {
			latenza_totale.add(latenzaProva7.get(i));
		}
		// verifico che la prova sia valida e proseguo i calcoli
		if (__provaValida(latenza_totale)) {
			for (int i = 0; i < latenzaProva3.size(); i++) {
				latenzaProva3_6.add(latenzaProva3.get(i));
			}
			for (int i = 0; i < latenzaProva6.size(); i++) {
				latenzaProva3_6.add(latenzaProva6.get(i));
			}
			for (int i = 0; i < latenzaProva4.size(); i++) {
				latenzaProva4_7.add(latenzaProva4.get(i));
			}
			for (int i = 0; i < latenzaProva7.size(); i++) {
				latenzaProva4_7.add(latenzaProva7.get(i));
			}
			sd_3_6 = data_stage3.getMYDeviazioneStandard(latenzaProva3_6);
			sd_4_7 = data_stage3.getMYDeviazioneStandard(latenzaProva4_7);
			
			media3 = data_stage3.getMedia(latenzaProva3);
			media4 = data_stage4.getMedia(latenzaProva4);
			media6 = data_stage6.getMedia(latenzaProva6);
			media7 = data_stage7.getMedia(latenzaProva7);
			media6_3 = media6 - media3;
			media7_4 = media7 - media4;
			
			d3_6 = media6_3 / sd_3_6;
			d4_7 = media7_4 / sd_4_7;
			D = (d3_6 + d4_7) / 2;
			__formattazioneFine();
			if (identificativo_nome.equalsIgnoreCase("")){
				identificativo_nome = getString(R.string.unknown);
			}
//			textLeft1.setText(getString(R.string.participant_name)+identificativo_nome
//						+"\n"+"D:\n"+__arrotonda(D, 3));
			spiega.setText(getString(R.string.participant_name)+identificativo_nome
					+"\n"+__setTextFinale2(D));
		} else {
			__formattazioneFine();
			spiega.setText(getString(R.string.prova_non_valida)+ getString(R.string.testofinale6));
		}
	}
	private String  __setTextFinale (double d){
		String testoFinale=null;
		String d_score = ""+__arrotonda(d, 3);
		String magnitude  = null;
		String preferred = null;
		String non_preferred = null;
		if (Math.abs(d)>0.15){
			magnitude = getString(R.string.slight);
		}
		if (Math.abs(d)>0.35){
			magnitude = getString(R.string.moderate);
		}
		if (Math.abs(d)>= 0.65){
			magnitude = getString(R.string.strong);
		}
//		=================================
		if (d>=0.0){
			preferred = getString(R.string.male);
		}
		if (d<0.0){
			preferred = getString(R.string.female);
		}
		if (d<0.0){
			non_preferred = getString(R.string.male);
		}
		if (d>=0.0){
			non_preferred = getString(R.string.female);
		}
//		===================================
		testoFinale = ""+getString(R.string.testofinale1)+" "+d_score+getString(R.string.testofinale2)+" "+magnitude+" "+
			getString(R.string.testofinale3)+" "+preferred+" "+getString(R.string.testofinale4)+" "
					+non_preferred+getString(R.string.testofinale6);
		
		return testoFinale;
	}
	private String  __setTextFinale2 (double d){
//		float testo_dimensioni = spiega.getTextSize();
//		testo_dimensioni = testo_dimensioni+2;
//		spiega.setTextSize(18);
		String testoFinale=null;
		String d_score_text = ""+__arrotonda(d, 3);
		d_score_text= Html.fromHtml("<b>"+d_score_text+"</b>").toString();
		double d_score = __arrotonda(d, 3);
		String spiega_estesa  = null;
//		=================================
		if (d_score>=0.65){
			spiega_estesa = getString(R.string.testofinalecompleto1);
		}
		else if (d_score<0.65 && d_score >=0.35){
			spiega_estesa = getString(R.string.testofinalecompleto2);
		}
		else if (d_score<0.35 && d_score >=0.15){
			spiega_estesa = getString(R.string.testofinalecompleto3);
		}
		else if (d_score<0.15 && d_score >=-0.15){
			spiega_estesa = getString(R.string.testofinalecompleto4);
		}
		else if (d_score<-0.15 && d_score >=-0.35){
			spiega_estesa = getString(R.string.testofinalecompleto5);
		}
		else if (d_score<-0.35 && d_score >=-0.65){
			spiega_estesa = getString(R.string.testofinalecompleto6);
		}
		else if (d_score <-0.65){
			spiega_estesa = getString(R.string.testofinalecompleto7);
		}
//		===================================
		testoFinale = ""+getString(R.string.testofinale1)+" "
					+d_score_text+getString(R.string.testofinale2)+" "+spiega_estesa+ getString(R.string.testofinale6);
		
		return testoFinale;
	}

	private void __formattazioneFine() {
		textLeft1.setVisibility(TextView.GONE);
//		textLeft1.setText("D: " + D);
		textLeft2.setVisibility(TextView.GONE);
		textRight1.setVisibility(TextView.GONE);
		textRight2.setVisibility(TextView.GONE);
		textAndLeft.setVisibility(TextView.GONE);
		textAndRight.setVisibility(TextView.GONE);
		buttonSX.setVisibility(Button.INVISIBLE);
		buttonDX.setVisibility(Button.GONE);
		item.setVisibility(TextView.GONE);
		tv_contatore.setVisibility(TextView.GONE);
		tv_sequenza.setVisibility(TextView.GONE);
		linearLayoutScroll.setVisibility(LinearLayout.VISIBLE);
		viewUp.setVisibility(View.GONE);
		viewDown.setVisibility(View.GONE);
		SX_view.setVisibility(View.GONE);
		DX_view.setVisibility(View.GONE);
		exit.setVisibility(Button.VISIBLE);
		Linkify.addLinks(spiega, Linkify.WEB_URLS);
	}

	private void __tolgoLatenzaOltre1000(ArrayList<Long> lat, ArrayList<Long> inizio, ArrayList<Long> fine) {
		try {
			int count;
			if (inizio.size()>fine.size()){
				count = fine.size();
			}
			else{
				count = inizio.size();
			}
			for (int i = 0; i < count; i++) {
//				if (i<fine.get(i) && i < inizio.get(i)){
//					questo controllo l'ho messo perchè se vado velocissimo mi da errore: index 20, size 20
					lat.add(fine.get(i) - inizio.get(i));
//				}
			}
			for (int i = 0; i < lat.size(); i++) {
				if (lat.get(i) > 10000) {
					lat.remove(i);
					System.out.println("remove "+lat.get(i));
				}
			}
		} catch (Exception e) {
			Toast.makeText(getApplicationContext(), "ERROR: "+e.toString()+
					"\nMetodo __tolgoLatenzaOltre1000(latenza, inizio, fine)", Toast.LENGTH_LONG).show();			
		}
	
	}
	private ArrayList<Long> __tolgoLatenzaOltre1000(ArrayList<Long> latenza) {
			for (int i = 0; i < latenza.size(); i++) {
				if (latenza.get(i) > 10000) {
					latenza.remove(i);
				}
			}		
		return latenza;
	}

	private boolean __provaValida(ArrayList<Long> lat) {// elimino la prova se più del 10% delle selezioni hanno un														
		boolean ok = true; // tempo di latenza  minore di 300 millisec
		int _10_per100 = lat.size() / 10;
		int counter_min300 = 0;
		for (int i = 0; i < lat.size(); i++) {
			if (lat.get(i) < 300) {
				counter_min300++;
				System.out.println("<300 "+lat.get(i));
			}
		}
		if (counter_min300 > _10_per100) {
			ok = false;
		}
		return ok;
	}

	private void __prendi_fine_tempo(ArrayList<Long> array, ArrayList<Long> arrayInizio,int counter, boolean presoPrimoTempo) {
		if (presoPrimoTempo){
//			verifico che il counter della parola al centro dello schermo non sia troppo grande rispetto alla dimensione 
//			dell'array di tempi presi alla visualizzazione dello stesso
			if(counter < arrayInizio.size()){
				long latenza = System.currentTimeMillis()-arrayInizio.get(counter);
//				e faccio che togliere ora le eventuali latenze > 300
					if (latenza < 10000){
						array.add(latenza);
					}				
			}		
			for(int i =0; i< array.size(); i++){
				System.out.println("latenza"+i+" "+array.get(i));
			}
			presoPrimoTempo = false;
		}
	}
	private void __prendi_inizio_tempo(ArrayList<Long> array) {
		array.add(System.currentTimeMillis());
		preso_inizio_tempo = true;
	}
	private void __prendi_inizio_tempo(ArrayList<Long> array, long tempo) {
		array.add(tempo);
		preso_inizio_tempo = true;
	}

	private double __arrotonda(double numeroDaArrotonadare, int numeroDiCifreDecimaliDesiderate){
		double risultato =0;
		risultato = Math.round(numeroDaArrotonadare * Math.pow(10, numeroDiCifreDecimaliDesiderate))/
					Math.pow(10, numeroDiCifreDecimaliDesiderate);		
		return risultato;
	}
	private void __algoritmoBottone (int qualeBottone, boolean qualeErrore){
//		if (controllo){
//			controllo = false;
		if (tappe == SPIEGA1) {
			__togliSpiega();
			if (conta_item < blocco.getDimensioneTrial()) {
				tv_contatore.setText("" + (conta_item + 1));
				item.setText(blocco.getTrial().get(conta_item));
				//item.setBackgroundColor(Color.BLACK);
			}
			// incremento il contatore generale: al prossimo click
			// incomincia la prova
			tappe++;		
		}
		// =====================================================================
		else if (tappe == BLOCCO1) { 
//			if (controllo){
//				controllo = false;
			if (!xRosso.isShown()) {
				blocco.play(qualeBottone);
					__fineBlocco(CATEGORIA_ARRAY3, CATEGORIA_ARRAY4, 
							null, null, _20, BLOCCO2, SPIEGA2, "2/7", spiega2_string);
			} else {
				if (qualeErrore) {
					xRosso.setVisibility(View.INVISIBLE);
					conta_item++;
					__setText();
					qualeErrore = false;
						__fineBlocco(CATEGORIA_ARRAY3, CATEGORIA_ARRAY4, 
								null, null, _20, BLOCCO2, SPIEGA2, "2/7", spiega2_string);
				}
			}
//			controllo = true;
//			}
		}
		// ==============================================================
		else if (tappe == SPIEGA2) {
			__togliSpiega();
			tappe++;
		}
		// ==============================================================
		else if (tappe == BLOCCO2) { 
//			if (controllo){
//				controllo = false;
			if (!xRosso.isShown()) {
				blocco.play(qualeBottone);
					__fineBlocco(CATEGORIA_ARRAY1, CATEGORIA_ARRAY2, 
							CATEGORIA_ARRAY3, CATEGORIA_ARRAY4, _20, BLOCCO3, SPIEGA3, "3/7", spiega3_string);
			} else {
				if (qualeErrore) {
					xRosso.setVisibility(View.INVISIBLE);
					conta_item++;
					__setText();
					qualeErrore = false;
						__fineBlocco(CATEGORIA_ARRAY1, CATEGORIA_ARRAY2, 
								CATEGORIA_ARRAY3, CATEGORIA_ARRAY4, _20, BLOCCO3, SPIEGA3, "3/7", spiega3_string);
				}
			}
//			controllo = true;
//			}
		}
		// ===============================================================
		else if (tappe == SPIEGA3) {
			__togliSpiega();
			tappe++;
			tempo1 = System.currentTimeMillis();
			__prendi_inizio_tempo(inizio_stage3, tempo1);
//			nuovo_testo = true dopo che ho messo il primo item della serie, successivamente nuovo_testo
//			sarà true quando gli item successivi saranno messi nell'handler
			nuovo_testo = true;
//			c è il contatore per il System.out di controllo
			c =0;
		}
		// ===================================================================
		else if (tappe == BLOCCO3) { 
//			if (controllo){
//				controllo = false;
			if (!xRosso.isShown()) {
				if (nuovo_testo){
				tempo2 = System.currentTimeMillis();
				__prendi_inizio_tempo(fine_stage3, tempo2);
				latenzaProva3.add((tempo2-tempo1));
				System.out.println(">>> a"+c+" "+(tempo2-tempo1)+" >>>latenzaProva3.size: "+ latenzaProva3.size());
				c++;
				}
				nuovo_testo=false;
//				System.out.println(""+conta_item+" latenza "+(fine_stage3.get(conta_item)- inizio_stage3.get(conta_item)));
//				__prendi_fine_tempo(latenzaProva3, inizio_stage3, conta_item, preso_inizio_tempo);
				
				blocco.play(qualeBottone);
				
//				System.out.println(""+inizio_stage3.size()+"  "+fine_stage3.size());
		
				
					__fineBlocco(CATEGORIA_ARRAY1, CATEGORIA_ARRAY2, CATEGORIA_ARRAY3, CATEGORIA_ARRAY4, 
							_40, BLOCCO4, SPIEGA4, "4/7", spiega4_string);
			} else {
				if (qualeErrore) {
					xRosso.setVisibility(View.INVISIBLE);
					conta_item++;
					__setText();
					qualeErrore = false;
						__fineBlocco(CATEGORIA_ARRAY1, CATEGORIA_ARRAY2, CATEGORIA_ARRAY3, CATEGORIA_ARRAY4, 
								_40, BLOCCO4, SPIEGA4, "4/7", spiega4_string);
				}
			}
//			controllo = true;
//			}
		}
		// ===================================================================
		else if (tappe == SPIEGA4) {
			System.out.println(""+inizio_stage3.size()+"  "+fine_stage3.size());
			__togliSpiega();
			tappe++;
//			inizio_stage3.remove(inizio_stage3.size() - 1);
			tempo1 = System.currentTimeMillis();
			__prendi_inizio_tempo(inizio_stage4, tempo1);
			nuovo_testo = true;
			c =0;
		}
		// ===================================================================
		else if (tappe == BLOCCO4) { 
			if (!xRosso.isShown()) {
				if (nuovo_testo){
					tempo2 = System.currentTimeMillis();
				__prendi_inizio_tempo(fine_stage4, tempo2);
				latenzaProva4.add((tempo2-tempo1));
				System.out.println(">>> b"+c+" "+(tempo2-tempo1)+" >>>latenzaProva4.size: "+ latenzaProva4.size());
				c++;
				}
				nuovo_testo = false;
//				__prendi_fine_tempo(latenzaProva4, inizio_stage4,conta_item, preso_inizio_tempo);
				blocco.play(qualeBottone);
					__fineBlocco(CATEGORIA_ARRAY1, CATEGORIA_ARRAY2, null, null, 
							_20, BLOCCO5, SPIEGA5, "5/7", spiega5_string);
			} else {
				if (qualeErrore) {
					xRosso.setVisibility(View.INVISIBLE);
					conta_item++;
					__setText();
					qualeErrore = false;
						__fineBlocco(CATEGORIA_ARRAY1, CATEGORIA_ARRAY2, null, null, 
								_20, BLOCCO5, SPIEGA5, "5/7", spiega5_string);
				}
			}
		}
		// ==============================================================
		else if (tappe == SPIEGA5) {
			System.out.println(""+inizio_stage3.size()+"  "+fine_stage3.size());
			__togliSpiega();
			tappe++;
//			inizio_stage4.remove(inizio_stage4.size() - 1);
		}
		// ==============================================================
		else if (tappe == BLOCCO5) { 
			if (!xRosso.isShown()) {
				blocco.play(qualeBottone);
					__fineBlocco(CATEGORIA_ARRAY1, CATEGORIA_ARRAY2, CATEGORIA_ARRAY3, CATEGORIA_ARRAY4, 
							_20, BLOCCO6, SPIEGA6, "6/7", spiega6_string);
			} else {
				if (qualeErrore) {
					xRosso.setVisibility(View.INVISIBLE);
					conta_item++;
					__setText();
					qualeErrore = false;
						__fineBlocco(CATEGORIA_ARRAY1, CATEGORIA_ARRAY2, CATEGORIA_ARRAY3, CATEGORIA_ARRAY4, 
								_20, BLOCCO6, SPIEGA6, "6/7", spiega6_string);
				}
			}
		}
		// ==============================================================
		else if (tappe == SPIEGA6) {
			__togliSpiega();
			tappe++;
			tempo1 = System.currentTimeMillis();
			__prendi_inizio_tempo(inizio_stage6, tempo1);
			nuovo_testo = true;
			c =0;
		}
		// ==============================================================
		else if (tappe == BLOCCO6) { 
			if (!xRosso.isShown()) {
				if (nuovo_testo){
					tempo2 = System.currentTimeMillis();
				__prendi_inizio_tempo(fine_stage6, tempo2);
				latenzaProva6.add((tempo2-tempo1));
				System.out.println(">>> c"+c+" "+(tempo2-tempo1)+" >>>latenzaProva6.size: "+ latenzaProva6.size());
				c++;
				}
				nuovo_testo = false;
//				__prendi_fine_tempo(latenzaProva6, inizio_stage6, conta_item, preso_inizio_tempo);
				blocco.play(qualeBottone);
					__fineBlocco(CATEGORIA_ARRAY1, CATEGORIA_ARRAY2, CATEGORIA_ARRAY3, CATEGORIA_ARRAY4, 
							_40, BLOCCO7, SPIEGA7, "7/7", spiega7_string);
			} else {
				if (qualeErrore) {
					xRosso.setVisibility(View.INVISIBLE);
					conta_item++;
					__setText();
					qualeErrore = false;
						__fineBlocco(CATEGORIA_ARRAY1, CATEGORIA_ARRAY2, CATEGORIA_ARRAY3, CATEGORIA_ARRAY4, 
								_40, BLOCCO7, SPIEGA7, "7/7", spiega7_string);
				}
			}
		}
		// ==============================================================
		else if (tappe == SPIEGA7) {
			System.out.println(""+inizio_stage3.size()+"  "+fine_stage3.size());
			__togliSpiega();
			tappe++;
			tempo1 = System.currentTimeMillis();
			__prendi_inizio_tempo(inizio_stage7, tempo1);
			nuovo_testo = true;
			c =0;
//			inizio_stage6.remove(inizio_stage6.size() - 1);
		}
		// ==============================================================
		else if (tappe == BLOCCO7) {
			if (!xRosso.isShown()) {
				if (nuovo_testo){
					tempo2 = System.currentTimeMillis();
				__prendi_inizio_tempo(fine_stage7, tempo2);
				latenzaProva7.add((tempo2-tempo1));
				System.out.println(">>> d"+c+" "+(tempo2-tempo1)+" >>>latenzaProva7.size: "+ latenzaProva7.size());
				c++;
				}
				nuovo_testo = false;
//				__prendi_fine_tempo(latenzaProva7, inizio_stage7, conta_item, preso_inizio_tempo);
				blocco.play(qualeBottone);
				if (conta_item == blocco.getTrial().size()) {
//					__fine();
//					__fine2();
//					__fine3();
					__fine4();
				}
			} else {
				if (qualeErrore) {
					xRosso.setVisibility(View.INVISIBLE);
					conta_item++;
					__setText();
					qualeErrore = false;
					if (conta_item == blocco.getTrial().size()) {
//						__fine();
//						__fine2();
//						__fine3();
						__fine4();
					}
				}
			}
		}
		
//		controllo = true;
//	}
	}

	@Override
	public void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		
		__setOrientation();	

		requestWindowFeature(Window.FEATURE_NO_TITLE);		
		getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
				WindowManager.LayoutParams.FLAG_FULLSCREEN);
		
		__controllaModalitaInterazione();
			
		// SharedPreferences prefs =
		// getSharedPreferences(getString(R.string.KEY_PREFERENCE),
		// Context.MODE_PRIVATE);				
		__init();		
		
		IDENT = getPackageName()+".identificativo";
		Intent intent=getIntent(); 
		identificativo_nome = intent.getStringExtra(IDENT);
		
		__mettiSpiega(SPIEGA1, "1/7", spiega1_string);
		blocco = new Blocco(CATEGORIA_ARRAY1, CATEGORIA_ARRAY2, null, null,
				_20, BLOCCO1);

		handler = new Handler() {
			@Override
			public void handleMessage(Message msg) {
//				if (c < 1) {//non più questo controllo, stoppo il thread alla fine, ogni volta				
					if (conta_item < blocco.getTrial().size()) {
						__settaColoreItem();
						
						item.setText(blocco.getTrial().get(conta_item));
						if (tappe == BLOCCO3) {
							tempo1 = System.currentTimeMillis();
							__prendi_inizio_tempo(inizio_stage3, tempo1);	
//							un nuovo testo è stato messo, quindi potrò prendere un nuova latenza
							nuovo_testo = true;
						}
						if (tappe == BLOCCO4) {
							tempo1 = System.currentTimeMillis();
							__prendi_inizio_tempo(inizio_stage4, tempo1);
							nuovo_testo = true;
						}
						if (tappe == BLOCCO6) {
							tempo1 = System.currentTimeMillis();
							__prendi_inizio_tempo(inizio_stage6, tempo1);
							nuovo_testo = true;
						}
						if (tappe == BLOCCO7) {
							tempo1 = System.currentTimeMillis();
							__prendi_inizio_tempo(inizio_stage7, tempo1);
							nuovo_testo = true;
						}
						tv_contatore.setText("" + (conta_item + 1));
						
						thread.stopThread();
						
					} 
					else {
						System.out.println("ERROR: " + blocco.trial.size()
										+ " è minore di " + conta_item+"\ncontrollo di handleMessage");
					}
//				}
//				thread.stopThread();
			}
		};
		
		buttonSX.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				if (haptic_feedback){
				vibrator.vibrate(30);
				}
				__algoritmoBottone(BOTTONE_SX, errorDx);
			}
		});
		buttonDX.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				if (haptic_feedback){
				vibrator.vibrate(30);
				}
				__algoritmoBottone(BOTTONE_DX, errorSx);
			}
		});
		SX_view.setOnTouchListener(new View.OnTouchListener() {			
			@Override
			public boolean onTouch(View v, MotionEvent event) {
				switch (event.getAction()) {
				case MotionEvent.ACTION_DOWN:
					if (haptic_feedback){
					vibrator.vibrate(30);
					}
					SX_view.setBackgroundColor(Color.argb(100, 216, 117, 24));
//					System.out.println("down");
//					__algoritmoBottone(BOTTONE_SX, errorDx);
					break;								
				case MotionEvent.ACTION_UP:
					__algoritmoBottone(BOTTONE_SX, errorDx);
					SX_view.setBackgroundColor(Color.argb(50, 150, 150, 150));
//					item.setBackgroundColor(Color.BLACK);
					break;	
				default:
					break;
				}
				return true;
			}
		});
	
		DX_view.setOnTouchListener(new View.OnTouchListener() {			
			@Override
			public boolean onTouch(View v, MotionEvent event) {
				switch (event.getAction()) {
				case MotionEvent.ACTION_DOWN:
					if (haptic_feedback){
					vibrator.vibrate(30);
					}
					DX_view.setBackgroundColor(Color.argb(100, 216, 117, 24));
//					__algoritmoBottone(BOTTONE_DX, errorSx);
					break;								
				case MotionEvent.ACTION_UP:
//					System.out.println("up");
					__algoritmoBottone(BOTTONE_DX, errorSx);
					DX_view.setBackgroundColor(Color.argb(50, 150, 150, 150));
					//item.setBackgroundColor(Color.BLACK);
					break;	
				default:
					break;
				}
				return true;
			}
		});
		
	
		if (modalita_interazione == HALF_SCREEN_MODE){			
		spiega.setOnClickListener(new View.OnClickListener() {			
			@Override
			public void onClick(View v) {
//				potrebbe essere anche l'inverso, BOTTONE_SX, errorDx
				if (haptic_feedback){
				vibrator.vibrate(30);
				}
				__algoritmoBottone(BOTTONE_DX, errorSx);
			}
		});
		linear_layout_partebassa.setOnClickListener(new View.OnClickListener() {			
			@Override
			public void onClick(View v) {
				if (haptic_feedback){
				vibrator.vibrate(30);
				}
				__algoritmoBottone(BOTTONE_DX, errorSx);
			}
		});
		}
		
		exit.setOnClickListener(new View.OnClickListener() {			
			@Override
			public void onClick(View v) {
				if (haptic_feedback){
				vibrator.vibrate(30);
				}
				setResult(Activity.RESULT_OK);
				FirstActivity.finito = true;
				finish();
				int pid = android.os.Process.myPid();
				android.os.Process.killProcess(pid);		

			}
		});
		
	}

	@Override
	public void onBackPressed() {
//		super.onBackPressed();
		
//		int pid = android.os.Process.myPid();
//		android.os.Process.killProcess(pid);
		showDialog(DIALOG_SICURO_USCIRE);
	}
	
	@Override
    protected Dialog onCreateDialog(int id){
    	super.onCreateDialog(id);
    	Dialog dialog = null;
    	switch (id) {	
		case DIALOG_SICURO_USCIRE:
			AlertDialog.Builder aboutBuilder_dialog = new AlertDialog.Builder(this);
			aboutBuilder_dialog.setTitle(R.string.vuoi_terminare_test);	
			aboutBuilder_dialog.setIcon(R.drawable.iat_ic);
//			aboutBuilder_dialog.setMessage("");
			aboutBuilder_dialog.setCancelable(false);
			aboutBuilder_dialog.setPositiveButton(getString(R.string.si), new DialogInterface.OnClickListener() {				
				@Override
				public void onClick(DialogInterface dialog, int which) {
//					setResult(Activity.RESULT_OK);
//					finish();
//					if (haptic_feedback){
//						vibrator.vibrate(30);
//					}
					int pid = android.os.Process.myPid();
					android.os.Process.killProcess(pid);						
					
				}
			});
			aboutBuilder_dialog.setNegativeButton(getString(R.string.no), new DialogInterface.OnClickListener() {				
				@Override
				public void onClick(DialogInterface dialog, int which) {
//					non serve, dismette da solo
//					dismissDialog(DIALOG_SICURO_USCIRE);
//					if (haptic_feedback){
//						vibrator.vibrate(30);
//					}
				}
			});
			dialog = aboutBuilder_dialog.create();
			break;				
		default:
			break;
		}
    	return dialog;
    }

	public class Thread extends java.lang.Thread {
		Handler handler;
		boolean running;
		int velocità = 250;
//		int velocità = 1250;

		public Thread() {
			super();
		}

		public Thread(Handler h) {
			super();
			this.handler = h;
		}

		public void mystart() {
			running = true;
			super.start();
		}

		public void stopThread() {
			running = false;
		}

		@Override
		public void run() {
//			c =0;
			while (running) {
				try {					
					Thread.sleep(velocità);
//					System.out.println(""+c+" inizio");
				} catch (InterruptedException e) {
					e.printStackTrace();
				}
//				System.out.println(">>> RUN");
				Message msg = handler.obtainMessage();
				handler.sendMessage(msg);
				stopThread();
//				System.out.println(""+c+" fine");
//				c++;
			}
		}

	}

	// ============================================================================
	public class Blocco {
		public ArrayList<String> trial /* =new ArrayList<String>() */;
		String[] categoria1;
		String[] categoria2;
		String[] categoria3;
		String[] categoria4;
		ArrayList<String> categoriaArray1;
		ArrayList<String> categoriaArray2;
		ArrayList<String> categoriaArray3;
		ArrayList<String> categoriaArray4;
		int numeroTrial;

		private void __init_() {
			categoriaArray1 = new ArrayList<String>();
			categoriaArray2 = new ArrayList<String>();
			categoriaArray3 = new ArrayList<String>();
			categoriaArray4 = new ArrayList<String>();
		}

		// ### COSTRUTTORE
		Blocco(String[] categoria1, String[] categoria2, String[] categoria3,
				String[] categoria4, int numeroTrial, int numeroBlocco) {
			__init_();

			switch (numeroBlocco) {
			case BLOCCO1:// maschi-femmine
				if (random.nextInt(2) == 0) {
					textLeft1.setText(maschi);
					textRight1.setText(femmine);
					categoria = MASCHI;
					mem_cat[0] = maschi;
					mem_cat[1] = femmine;
				} else {
					textLeft1.setText(femmine);
					textRight1.setText(maschi);
					categoria = FEMMINE;
					mem_cat[0] = femmine;
					mem_cat[1] = maschi;
				}
				break;
			case BLOCCO2:// carriera-famiglia
				if (random.nextInt(2) == 0) {
					textLeft1.setText(carriera);
					textRight1.setText(famiglia);
					categoria = CARRIERA;
					mem_cat[2] = carriera;
					mem_cat[3] = famiglia;
				} else {
					textLeft1.setText(famiglia);
					textRight1.setText(carriera);
					categoria = FAMIGLIA;
					mem_cat[2] = famiglia;
					mem_cat[3] = carriera;
				}
				break;
			case BLOCCO3:// maschi-femmine/carriera-famiglia
				textLeft1.setText(IATActivity.mem_cat[0]);
				textRight1.setText(IATActivity.mem_cat[1]);
				textLeft2.setText(IATActivity.mem_cat[2]);
				textRight2.setText(IATActivity.mem_cat[3]);
				if (mem_cat[0].equalsIgnoreCase(femmine)
						&& mem_cat[2].equalsIgnoreCase(carriera)) {
					categoria = FEMMINE_CARRIERA;
				}
				if (mem_cat[0].equalsIgnoreCase(femmine)
						&& mem_cat[2].equalsIgnoreCase(famiglia)) {
					categoria = FEMMINE_FAMIGLIA;
				}
				if (mem_cat[0].equalsIgnoreCase(maschi)
						&& mem_cat[2].equalsIgnoreCase(famiglia)) {
					categoria = MASCHI_FAMIGLIA;
				}
				if (mem_cat[0].equalsIgnoreCase(maschi)
						&& mem_cat[2].equalsIgnoreCase(carriera)) {
					categoria = MASCHI_CARRIERA;
				}
				break;
			case BLOCCO4:// maschi-femmine/carriera-famiglia
				textLeft1.setText(IATActivity.mem_cat[0]);
				textRight1.setText(IATActivity.mem_cat[1]);
				textLeft2.setText(IATActivity.mem_cat[2]);
				textRight2.setText(IATActivity.mem_cat[3]);
				if (mem_cat[0].equalsIgnoreCase(femmine)
						&& mem_cat[2].equalsIgnoreCase(carriera)) {
					categoria = FEMMINE_CARRIERA;
				}
				if (mem_cat[0].equalsIgnoreCase(femmine)
						&& mem_cat[2].equalsIgnoreCase(famiglia)) {
					categoria = FEMMINE_FAMIGLIA;
				}
				if (mem_cat[0].equalsIgnoreCase(maschi)
						&& mem_cat[2].equalsIgnoreCase(famiglia)) {
					categoria = MASCHI_FAMIGLIA;
				}
				if (mem_cat[0].equalsIgnoreCase(maschi)
						&& mem_cat[2].equalsIgnoreCase(carriera)) {
					categoria = MASCHI_CARRIERA;
				}
				break;
			case BLOCCO5:// maschi-femmine
				textLeft1.setText(IATActivity.mem_cat[1]);
				textRight1.setText(IATActivity.mem_cat[0]);
				if (mem_cat[1].equalsIgnoreCase(femmine)) {
					categoria = FEMMINE;
				} else {
					categoria = MASCHI;
				}
				break;
			case BLOCCO6:// maschi-femmine/carriera-famiglia
				textLeft1.setText(IATActivity.mem_cat[0]);
				textRight1.setText(IATActivity.mem_cat[1]);
				textLeft2.setText(IATActivity.mem_cat[3]);
				textRight2.setText(IATActivity.mem_cat[2]);
				if (mem_cat[0].equalsIgnoreCase(femmine)
						&& mem_cat[3].equalsIgnoreCase(carriera)) {
					categoria = FEMMINE_CARRIERA;
				}
				if (mem_cat[0].equalsIgnoreCase(femmine)
						&& mem_cat[3].equalsIgnoreCase(famiglia)) {
					categoria = FEMMINE_FAMIGLIA;
				}
				if (mem_cat[0].equalsIgnoreCase(maschi)
						&& mem_cat[3].equalsIgnoreCase(famiglia)) {
					categoria = MASCHI_FAMIGLIA;
				}
				if (mem_cat[0].equalsIgnoreCase(maschi)
						&& mem_cat[3].equalsIgnoreCase(carriera)) {
					categoria = MASCHI_CARRIERA;
				}
				break;
			case BLOCCO7:// maschi-femmine/carriera-famiglia
				textLeft1.setText(IATActivity.mem_cat[0]);
				textRight1.setText(IATActivity.mem_cat[1]);
				textLeft2.setText(IATActivity.mem_cat[3]);
				textRight2.setText(IATActivity.mem_cat[2]);
				if (mem_cat[0].equalsIgnoreCase(femmine)
						&& mem_cat[3].equalsIgnoreCase(carriera)) {
					categoria = FEMMINE_CARRIERA;
				}
				if (mem_cat[0].equalsIgnoreCase(femmine)
						&& mem_cat[3].equalsIgnoreCase(famiglia)) {
					categoria = FEMMINE_FAMIGLIA;
				}
				if (mem_cat[0].equalsIgnoreCase(maschi)
						&& mem_cat[3].equalsIgnoreCase(famiglia)) {
					categoria = MASCHI_FAMIGLIA;
				}
				if (mem_cat[0].equalsIgnoreCase(maschi)
						&& mem_cat[3].equalsIgnoreCase(carriera)) {
					categoria = MASCHI_CARRIERA;
				}
				break;

			default:
				break;
			}

			
			this.categoria1 = categoria1;
			this.categoria2 = categoria2;
			this.categoria3 = categoria3;
			this.categoria4 = categoria4;
			this.numeroTrial = numeroTrial;

//			trial = __ottientiArrayCasuale(categoria1, categoria2, categoria3,
//					categoria4, numeroTrial, numeroBlocco);
			trial = __ottientiArrayCasuale2(categoria1, categoria2, categoria3, categoria4, numeroBlocco);

			for (int i = 0; i < categoria1.length; i++) {
				categoriaArray1.add(categoria1[i]);
				categoriaArray2.add(categoria2[i]);
				if (categoria3 != null) {
					categoriaArray3.add(categoria3[i]);
					categoriaArray4.add(categoria4[i]);
				}
			}

		}

		public boolean play(int bottone) {
			boolean b = false;
			if (conta_item == 40){
//				Toast.makeText(getApplicationContext(), "contaitem: "+conta_item, Toast.LENGTH_LONG).show();
				System.out.println( "contaitem: "+conta_item);
			}
			
			switch (categoria) {
			case MASCHI:// quale categoria è a sx
				if (!item.getText().toString().equalsIgnoreCase("")){
				if (bottone == BOTTONE_SX) {
					if (male.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {						
						conta_item++;
						__setText();
						b = true;
					} else {
						xRosso.setVisibility(View.VISIBLE);
						errorSx = true;
						errorDx = false;
					}
				} else {
					if (female.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						__setText();
						b = true;
					} else {
						xRosso.setVisibility(View.VISIBLE);
						errorDx = true;
						errorSx = false;
					}
				}
				}
				break;
			case FEMMINE:// quale categoria è a sx
				if(!item.getText().toString().equalsIgnoreCase("")){
				if (bottone == BOTTONE_SX) {
					if (female.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						__setText();
						b = true;
					} else {
						xRosso.setVisibility(View.VISIBLE);
						errorSx = true;
						errorDx = false;
					}
				} else {
					if (male.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						__setText();
						b = true;
					} else {
						xRosso.setVisibility(View.VISIBLE);
						errorDx = true;
						errorSx = false;
					}
				}
				}
				break;
			case CARRIERA:// quale categoria è a sx
				if(!item.getText().toString().equalsIgnoreCase("")){
				if (bottone == BOTTONE_SX) {
					if (career.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						__setText();
					} else {
						xRosso.setVisibility(View.VISIBLE);
						errorSx = true;
						errorDx = false;
					}
				} else {
					if (family.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						__setText();
					} else {
						xRosso.setVisibility(View.VISIBLE);
						errorDx = true;
						errorSx = false;
					}
				}
				}
				break;
			case FAMIGLIA:// quale categoria è a sx
				if(!item.getText().toString().equalsIgnoreCase("")){
				if (bottone == BOTTONE_SX) {
					if (family.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						__setText();
					} else {
						xRosso.setVisibility(View.VISIBLE);
						errorSx = true;
						errorDx = false;
					}
				} else {
					if (career.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						__setText();
					} else {
						xRosso.setVisibility(View.VISIBLE);						
						errorSx = false;
						errorDx = true;
					}
				}
				}
				break;
			case MASCHI_CARRIERA:// quale categoria è a sx
				if(!item.getText().toString().equalsIgnoreCase("")){
				if (bottone == BOTTONE_SX) {
					if (male.contains(item.getText().toString())
							|| career.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						// __settaColoreItem();
						__setText();
					} else {
						xRosso.setVisibility(View.VISIBLE);
						errorSx = true;
						errorDx = false;
					}
				} else {
					if (female.contains(item.getText().toString())
							|| family.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						// __settaColoreItem();
						__setText();
					} else {
						xRosso.setVisibility(View.VISIBLE);
						errorSx = false;
						errorDx = true;
					}
				}
				}
				break;
			case MASCHI_FAMIGLIA:// quale categoria è a sx
				if(!item.getText().toString().equalsIgnoreCase("")){
				if (bottone == BOTTONE_SX) {
					if (male.contains(item.getText().toString())
							|| family.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						// __settaColoreItem();
						__setText();
					} else {
						xRosso.setVisibility(View.VISIBLE);
						errorSx = true;
						errorDx = false;
					}
				} else {
					if (female.contains(item.getText().toString())
							|| career.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						// __settaColoreItem();
						__setText();
					} else {
						xRosso.setVisibility(View.VISIBLE);						
						errorSx = false;
						errorDx = true;
					}
				}
				}
				break;
			case FEMMINE_CARRIERA:// quale categoria è a sx
				if(!item.getText().toString().equalsIgnoreCase("")){
				if (bottone == BOTTONE_SX) {
					if (female.contains(item.getText().toString())
							|| career.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						// __settaColoreItem();
						__setText();
					} else {
						xRosso.setVisibility(View.VISIBLE);
						errorSx = true;
						errorDx = false;
					}
				} else {
					if (male.contains(item.getText().toString())
							|| family.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						// __settaColoreItem();
						__setText();
					} else {
						xRosso.setVisibility(View.VISIBLE);											
						errorSx = false;
						errorDx = true;
					}
				}
				}
				break;
			case FEMMINE_FAMIGLIA:// quale categoria è a sx
				if(!item.getText().toString().equalsIgnoreCase("")){
				if (bottone == BOTTONE_SX) {
					if (female.contains(item.getText().toString())
							|| family.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						// __settaColoreItem();
						__setText();
					} else {
						xRosso.setVisibility(View.VISIBLE);
						errorSx = true;
						errorDx = false;
					}
				} else {
					if (male.contains(item.getText().toString())
							|| career.contains(item.getText().toString())&&!item.getText().toString().equalsIgnoreCase("")) {
						conta_item++;
						// __settaColoreItem();
						__setText();
					} else {
						xRosso.setVisibility(View.VISIBLE);					
						errorSx = false;
						errorDx = true;
					}
				}
				}
				break;

			default:
				break;
			}
//			System.out.println("contaitem: "+conta_item);
//			controllo = true;
//			
//			}
			return b;
		
		}

		private ArrayList<String> __ottientiArrayCasuale(String[] a,String[] b, String[] c, String[] d, 
					int lunghezza, int numeroBlocco) {
			int quantoItemPerArray;
			if (numeroBlocco == BLOCCO3 || numeroBlocco == BLOCCO6) {
				quantoItemPerArray = ITEM_RANDOM_LONG_BLOOCO3e6;
			} else {
				quantoItemPerArray = ITEM_RANDOM_LONG;
			}
			ArrayList<String> array_list = new ArrayList<String>();
			for (int i = 0; i < lunghezza; i++) {
				array_list.add(null);
			}

			if (a != null) {
				int count = 0;
				while (count < quantoItemPerArray) {
					int r8 = random.nextInt(ITEM_DATI_LONG);
					int rX = random.nextInt(lunghezza);
					if (array_list.get(rX) == null) {
						array_list.set(rX, a[r8]);
						count++;
					}
				}
			}
			if (b != null) {
				int count = 0;
				while (count < quantoItemPerArray) {
					int r8 = random.nextInt(ITEM_DATI_LONG);
					int rX = random.nextInt(lunghezza);
					if (array_list.get(rX) == null) {
						array_list.set(rX, b[r8]);
						count++;
					}
				}
			}
			if (c != null) {
				int count = 0;
				while (count < quantoItemPerArray) {
					int r8 = random.nextInt(ITEM_DATI_LONG);
					int rX = random.nextInt(lunghezza);
					if (array_list.get(rX) == null) {
						array_list.set(rX, c[r8]);
						count++;
					}
				}
			}
			if (d != null) {
				int count = 0;
				while (count < quantoItemPerArray) {
					int r8 = random.nextInt(ITEM_DATI_LONG);
					int rX = random.nextInt(lunghezza);
					if (array_list.get(rX) == null) {
						array_list.set(rX, d[r8]);
						count++;
					}
				}
			}
			// ricorsivo che sembra funzioni per ricalcolare l'array casuale se
			// 2 item consecutivi dovessero essere uguali
			// for (int i = 1; i < array_list.size(); i++){
			// if (array_list.get(i).equalsIgnoreCase(array_list.get(i-1))/*&&
			// countRicorsivo <1000*/){
			// try {
			// __ottientiArrayCasuale(a, b, c, d, lunghezza, numeroBlocco);
			// } catch (StackOverflowError e) {
			// Toast.makeText(getApplicationContext(), "ERROR: "+e.toString(),
			// Toast.LENGTH_LONG).show();
			// }
			// // countRicorsivo ++;
			// }
			// }
			countRicorsivo = 0;
			return array_list;
		}
		
		private ArrayList<String> __ottientiArrayCasuale2(String[] a,String[] b, String[] c, String[] d, 
				int numeroBlocco) {
		int quantoItemPerArray;
		ArrayList<String> array_list = new ArrayList<String>();
		ArrayList<String> arrayA = new ArrayList<String>();
		ArrayList<String> arrayB = new ArrayList<String>();
		ArrayList<String> arrayC = new ArrayList<String>();
		ArrayList<String> arrayD = new ArrayList<String>();
		if (numeroBlocco == BLOCCO3 || numeroBlocco == BLOCCO6) {
			quantoItemPerArray = ITEM_RANDOM_LONG_BLOOCO3e6;
		} else {
			quantoItemPerArray = ITEM_RANDOM_LONG;			
		}
		if (a!=null){
//			trasformo gli array in arrauList
			for (int i =0; i<a.length; i++){
				arrayA.add(a[i]);
			}
//			a parte nei blocchi 3 e 6, gli arraylist devono essere compoati da 10 elementi
			if (numeroBlocco != BLOCCO3 &&  numeroBlocco != BLOCCO6) {
				arrayA = __daArray_a_arraylist10(a);
			}
//			if (numeroBlocco == BLOCCO3 || numeroBlocco == BLOCCO6){
				Collections.shuffle(arrayA);
				for (int i =0; i< quantoItemPerArray; i++){
					array_list.add(arrayA.get(i));
				}				
//			}			
		}
		if (b!=null){
//			trasformo gli array in arrauList
			for (int i =0; i<b.length; i++){
				arrayB.add(b[i]);
			}
//			a parte nei blocchi 3 e 6, gli arraylist devono essere compoati da 10 elementi
			if (numeroBlocco != BLOCCO3 &&  numeroBlocco != BLOCCO6) {
				arrayB = __daArray_a_arraylist10(b);
			}
//			if (numeroBlocco == BLOCCO3 || numeroBlocco == BLOCCO6){
				Collections.shuffle(arrayB);
				for (int i =0; i< quantoItemPerArray; i++){
					array_list.add(arrayB.get(i));
				}				
//			}			
		}
		if (c!=null){
//			trasformo gli array in arrauList
			for (int i =0; i<c.length; i++){
				arrayC.add(c[i]);
			}
//			a parte nei blocchi 3 e 6, gli arraylist devono essere compoati da 10 elementi
			if (numeroBlocco != BLOCCO3 &&  numeroBlocco != BLOCCO6) {
				arrayC = __daArray_a_arraylist10(c);
			}
//			if (numeroBlocco == BLOCCO3 || numeroBlocco == BLOCCO6){
				Collections.shuffle(arrayC);
				for (int i =0; i< quantoItemPerArray; i++){
					array_list.add(arrayC.get(i));
				}				
//			}			
		}
		if (d!=null){
//			trasformo gli array in arrauList
			for (int i =0; i<d.length; i++){
				arrayD.add(d[i]);
			}
//			a parte nei blocchi 3 e 6, gli arraylist devono essere compoati da 10 elementi
			if (numeroBlocco != BLOCCO3 &&  numeroBlocco != BLOCCO6) {
				arrayD = __daArray_a_arraylist10(d);
			}
//			if (numeroBlocco == BLOCCO3 || numeroBlocco == BLOCCO6){
				Collections.shuffle(arrayD);
				for (int i =0; i< quantoItemPerArray; i++){
					array_list.add(arrayD.get(i));
				}				
//			}			
		}
		Collections.shuffle(array_list);
//		for (int i = 0; i < lunghezza; i++) {
//			array_list.add(null);
//		}
//
//		if (a != null) {
//			int count = 0;
//			while (count < quantoItemPerArray) {
//				int r8 = random.nextInt(ITEM_DATI_LONG);
//				int rX = random.nextInt(lunghezza);
//				if (array_list.get(rX) == null) {
//					array_list.set(rX, a[r8]);
//					count++;
//				}
//			}
//		}
//		if (b != null) {
//			int count = 0;
//			while (count < quantoItemPerArray) {
//				int r8 = random.nextInt(ITEM_DATI_LONG);
//				int rX = random.nextInt(lunghezza);
//				if (array_list.get(rX) == null) {
//					array_list.set(rX, b[r8]);
//					count++;
//				}
//			}
//		}
//		if (c != null) {
//			int count = 0;
//			while (count < quantoItemPerArray) {
//				int r8 = random.nextInt(ITEM_DATI_LONG);
//				int rX = random.nextInt(lunghezza);
//				if (array_list.get(rX) == null) {
//					array_list.set(rX, c[r8]);
//					count++;
//				}
//			}
//		}
//		if (d != null) {
//			int count = 0;
//			while (count < quantoItemPerArray) {
//				int r8 = random.nextInt(ITEM_DATI_LONG);
//				int rX = random.nextInt(lunghezza);
//				if (array_list.get(rX) == null) {
//					array_list.set(rX, d[r8]);
//					count++;
//				}
//			}
//		}
		return array_list;
	}
		private ArrayList<String> __daArray_a_arraylist10(String [] array){
			ArrayList<String> array_list = new ArrayList<String>();
			for (int i =0; i< array.length; i ++){
				array_list.add(array[i]);
			}
			for (int i =0; i<2; i++){
//				nextInt(8) perché l'indice dell'array va da 0 a 7
				array_list.add(array[random.nextInt(8)]);
			}
			return array_list;
		}
		
		public ArrayList<String> getTrial() {
			return trial;
		}
		public int getDimensioneTrial() {
			return trial.size();
		}

	}
	// ============================================================================
	public class DataSet {
		private double sommaValori;
		private double sommaQuadrati;
		private int numValori;
		private double media;
		private double deviazioneStandard;

		public DataSet() {
			this.numValori = 0;
			this.media = 0;
			this.deviazioneStandard = 0;
		}

		public void setAddValue(double valoreDecimale) {
			numValori++;
			this.sommaValori = sommaValori + valoreDecimale;
			this.media = sommaValori / numValori;
			this.sommaQuadrati = Math.pow(sommaValori, 2)
					+ Math.pow(valoreDecimale, 2);
			this.deviazioneStandard = Math.sqrt(((sommaQuadrati) - (1 / numValori)* (Math.pow(sommaValori, 2)))
							/ (numValori - 1));
		}

		public int getNumValori() {
			return numValori;
		}

		public double getMedia() {
			return media;
		}
		
		private double getMedia(ArrayList<Long> array){
			double sum = 0;
			for (int i=0; i<array.size(); i++) 
				sum += array.get(i);
			double media = sum/array.size();
			return media;
		}
		private double getMedia(ArrayList<Double> array, int nulla){
			double sum = 0;
			for (int i=0; i<array.size(); i++) 
				sum += array.get(i);
			double media = sum/array.size();
			return media;
		}
		
		public double getDeviazioneStandard2(ArrayList<Long> array){
			int sum=0;
			for (int i=0; i<array.size(); i++) {
				sum+=Math.pow(array.get(i)-getMedia(array),2);
			}
			double devstd = Math.sqrt(sum/array.size());
			return devstd;
		}
		public double getMYDeviazioneStandard(ArrayList<Long> array){
			double sd =0;
			double media = getMedia(array);
			ArrayList<Double> scarto = new ArrayList<Double>();
			for (int i =0; i< array.size(); i++){
				scarto.add(array.get(i)-media);
			}
			ArrayList<Double> quadrato = new ArrayList<Double>();
			for (int i =0; i< scarto.size(); i++){
				quadrato.add(Math.pow(scarto.get(i), 2));
			}
			double media_quadrati = getMedia(quadrato, 2);
			sd = Math.sqrt(media_quadrati);
			return sd;
		}

		public double getDeviazioneStandard() {
			return deviazioneStandard;
		}

	}
	// ============================================================================
}
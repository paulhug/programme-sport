package com.programmesport.s21hcfixture;
import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
public final class PolicyActivity extends Activity {
 @Override public void onCreate(Bundle b){super.onCreate(b);TextView text=new TextView(this);text.setPadding(32,40,32,32);
  text.setText("Outil de test S21. Écrit uniquement un jeu fictif identifié SYNTHETIC dans Health Connect : pas, distance, calories actives et totales, fréquence cardiaque, poids. Aucun accès en lecture, réseau, suppression ou export. Les données restent sur ce téléphone et accessibles aux seules applications auxquelles vous accordez séparément l’accès Health Connect. Les applications autorisées peuvent appliquer leur propre politique de synchronisation. L’outil ne modifie pas leurs réglages. Le checkpoint local permet de reprendre sans addition des mêmes enregistrements. Aucun lien ni transmission Samsung n’est garanti.");setContentView(text);}
}

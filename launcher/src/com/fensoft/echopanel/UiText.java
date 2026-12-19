package com.fensoft.echopanel;
import android.content.Context;
/** Localizes legacy diagnostic/validation messages only; never translate user content. */
public final class UiText {
 private UiText() {}
 public static String legacy(Context c,String text) {
  if(text==null)return "";
  if(text.equals("Application désactivée"))return c.getString(R.string.app_disabled);
  if(text.equals("Activité désactivée"))return c.getString(R.string.activity_disabled);
  if(text.equals("Activité privée"))return c.getString(R.string.activity_private);
  if(text.equals("Autorisation requise"))return c.getString(R.string.permission_required);
  if(text.equals("Fichier trop volumineux"))return c.getString(R.string.file_large);
  if(text.equals("Format non pris en charge"))return c.getString(R.string.format_unsupported);
  if(text.equals("Minimum supérieur au maximum"))return c.getString(R.string.min_above_max);
  if(text.startsWith("Valeur invalide : "))return c.getString(R.string.invalid_value)+text.substring(18);
  if(text.equals("Taille non prise en charge"))return c.getString(R.string.scale_unsupported);
  if(text.equals("Saisissez une adresse http:// ou https:// sans identifiants intégrés."))return c.getString(R.string.url_error);
  if(text.equals("Texte attendu : 1–500 caractères"))return c.getString(R.string.command_expected);
  if(text.equals("Une commande est déjà en cours"))return c.getString(R.string.command_busy);
  if(text.startsWith("Écoute : erreur "))return c.getString(R.string.listen_error)+text.substring("Écoute : erreur ".length());
  if(text.equals("Service d’écoute occupé"))return c.getString(R.string.listen_busy);
  if(text.equals("Désactivé"))return c.getString(R.string.disabled);
  if(text.equals("Connecté"))return c.getString(R.string.connected);
  if(text.equals("Connexion en cours"))return c.getString(R.string.mqtt_connecting);
  if(text.equals("Déconnecté ; nouvelle tentative"))return c.getString(R.string.mqtt_retry);
  if(text.startsWith("Échec de connexion ("))return c.getString(R.string.mqtt_failure);
  if(text.equals("Langue non prise en charge"))return c.getString(R.string.language_invalid);
  if(text.equals("connected"))return c.getString(R.string.connected);
  if(text.equals("disconnected"))return c.getString(R.string.disconnected);
  if(text.equals("disabled"))return c.getString(R.string.disabled);
  if(text.equals("connecting"))return c.getString(R.string.starting);
  if(text.startsWith("Valeur attendue : "))return c.getString(R.string.expected_value)+text.substring(17);
  if(text.equals("Saisissez le serveur MQTT et un port entre 1 et 65535 (sans préfixe URL)."))return c.getString(R.string.broker_error);
  return text;
 }
}

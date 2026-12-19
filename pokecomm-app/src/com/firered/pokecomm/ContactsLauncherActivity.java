package com.firered.pokecomm;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/**
 * Dedicated launcher entry point for Pokédex Contacts (DEX-OS v5.2),
 * opening MainActivity straight into the overhauled Contacts Directory tab.
 */
public class ContactsLauncherActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent i = new Intent(this, MainActivity.class);
        i.setAction("com.firered.pokecomm.OPEN_CONTACTS");
        i.putExtra(MainActivity.EXTRA_START_TAB, MainActivity.TAB_CONTACTS);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
        finish();
    }
}

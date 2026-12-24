package com.carsplit.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class AppPickerDialog {

    public interface OnAppSelectedListener {
        void onAppSelected(String packageName);
    }

    private static class AppEntry {
        final String label;
        final String packageName;
        final Drawable icon;

        AppEntry(String label, String packageName, Drawable icon) {
            this.label = label;
            this.packageName = packageName;
            this.icon = icon;
        }
    }

    public static void show(Context context, String title, OnAppSelectedListener listener) {
        PackageManager pm = context.getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);
        Set<String> seen = new HashSet<>();
        List<AppEntry> allApps = new ArrayList<>();

        String selfPkg = context.getPackageName();
        for (ResolveInfo ri : resolved) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(selfPkg) || seen.contains(pkg)) continue;
            seen.add(pkg);
            String label = ri.loadLabel(pm).toString();
            Drawable icon = ri.loadIcon(pm);
            allApps.add(new AppEntry(label, pkg, icon));
        }

        Collections.sort(allApps, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_app_picker, null);
        TextView tvTitle = view.findViewById(R.id.tvPickerTitle);
        EditText etSearch = view.findViewById(R.id.etSearchApp);
        ListView lvApps = view.findViewById(R.id.lvApps);

        tvTitle.setText(title);

        List<AppEntry> filtered = new ArrayList<>(allApps);
        BaseAdapter adapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return filtered.size();
            }

            @Override
            public AppEntry getItem(int position) {
                return filtered.get(position);
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View row = convertView;
                if (row == null) {
                    row = LayoutInflater.from(context).inflate(R.layout.item_app, parent, false);
                }
                AppEntry entry = getItem(position);
                ImageView iv = row.findViewById(R.id.ivItemIcon);
                TextView tvName = row.findViewById(R.id.tvItemName);
                TextView tvPkg = row.findViewById(R.id.tvItemPkg);

                iv.setImageDrawable(entry.icon);
                tvName.setText(entry.label);
                tvPkg.setText(entry.packageName);
                return row;
            }
        };

        lvApps.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s.toString().trim().toLowerCase(Locale.ROOT);
                filtered.clear();
                for (AppEntry entry : allApps) {
                    if (q.isEmpty()
                            || entry.label.toLowerCase(Locale.ROOT).contains(q)
                            || entry.packageName.toLowerCase(Locale.ROOT).contains(q)) {
                        filtered.add(entry);
                    }
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(view)
                .setNegativeButton("취소", null)
                .create();

        lvApps.setOnItemClickListener((parent, itemView, position, id) -> {
            AppEntry selected = filtered.get(position);
            dialog.dismiss();
            if (listener != null) {
                listener.onAppSelected(selected.packageName);
            }
        });

        dialog.show();
    }
}

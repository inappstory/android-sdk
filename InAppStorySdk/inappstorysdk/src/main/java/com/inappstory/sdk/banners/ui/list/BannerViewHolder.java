package com.inappstory.sdk.banners.ui.list;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.RecyclerView;

import com.inappstory.sdk.R;
import com.inappstory.sdk.banners.ui.banner.BannerView;
import com.inappstory.sdk.core.data.IBanner;

import java.util.Locale;

public class BannerViewHolder extends RecyclerView.ViewHolder {
    public BannerView bannerView;
    public int index;

    private IBanner banner;

    public IBanner banner() {
        return banner;
    }

    public BannerViewHolder(@NonNull View itemView) {
        super(itemView);
        bannerView = itemView.findViewById(R.id.bannerView);

    }

    public void bind(IBanner banner, int position) {
        this.banner = banner;
        String tag = "banner_" + position;
        bannerView.setTag(tag);
        ConstraintLayout.LayoutParams layoutParams = (ConstraintLayout.LayoutParams) bannerView.getLayoutParams();
        layoutParams.dimensionRatio = String.format(Locale.US, "%.0f:100",
                banner.bannerAppearance().singleBannerAspectRatio() * 100
        );
        bannerView.setBannerBackground(banner.bannerAppearance().backgroundDrawable());
        bannerView.requestLayout();
    }

}

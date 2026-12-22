package com.airbnb.deeplinkdispatch.sample;

import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;

import com.airbnb.deeplinkdispatch.DeepLink;
import com.airbnb.deeplinkdispatch.DeepLinkDispatch;
import com.airbnb.deeplinkdispatch.sample.benchmarkable.BenchmarkDeepLinkModuleRegistry;
import com.airbnb.deeplinkdispatch.sample.kaptlibrary.KaptLibraryDeepLinkModuleRegistry;
import com.airbnb.deeplinkdispatch.sample.ksplibrary.KspLibraryDeepLinkModuleRegistry;
import com.airbnb.deeplinkdispatch.sample.library.LibraryActivity;
import com.airbnb.deeplinkdispatch.sample.library.LibraryDeepLinkModuleRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowApplication;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.core.IsEqual.equalTo;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;

import androidx.core.app.TaskStackBuilder;

@Config(shadows = {ShadowTaskStackBuilder.class})
@RunWith(RobolectricTestRunner.class)
public class MainActivityTest {
  @Test
  public void testIntent() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://host/somePath/1234321"))
      .putExtra("TEST_EXTRA", "FOO");
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);
    Intent launchedIntent = shadowActivity.peekNextStartedActivityForResult().intent;
    assertThat(launchedIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, MainActivity.class)));

    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getStringExtra("arbitraryNumber"), equalTo("1234321"));
    assertThat(launchedIntent.getStringExtra("TEST_EXTRA"), equalTo("FOO"));
    assertThat(launchedIntent.getAction(), equalTo("deep_link_complex"));
    assertThat(launchedIntent.<Uri>getParcelableExtra(DeepLink.REFERRER_URI).toString(),
      equalTo("dld://host/somePath/1234321"));
    assertThat(launchedIntent.getData(), equalTo(Uri.parse("dld://host/somePath/1234321")));
    assertThat(launchedIntent.getStringExtra(DeepLink.URI),
      equalTo("dld://host/somePath/1234321"));
  }

  @Test
  public void testIntentViaMethodResult() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://host/methodResult/intent"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);
    Intent launchedIntent = shadowActivity.peekNextStartedActivityForResult().intent;
    assertThat(launchedIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, SecondActivity.class)));

    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getAction(), equalTo(MainActivity.ACTION_DEEP_LINK_INTENT));
  }

  @Test
  public void testIntentViaInnerClassMethodResult() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://innerClassDeeplink"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);
    Intent launchedIntent = shadowActivity.peekNextStartedActivityForResult().intent;
    assertThat(launchedIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, MainActivity.class)));

    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getAction(), equalTo(MainActivity.ACTION_DEEP_LINK_INNER));
  }

  @Test
  public void testIntentViaMethodResultWithFinalParameter() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://host/methodResultFinalParameter/intent"));
    intent.putExtra("finalExtra", "set by launcher");
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
            .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);
    Intent launchedIntent = shadowActivity.peekNextStartedActivityForResult().intent;
    assertThat(launchedIntent.getComponent(),
            equalTo(new ComponentName(deepLinkActivity, SecondActivity.class)));

    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getAction(), equalTo(MainActivity.ACTION_DEEP_LINK_INTENT));
    assertThat(launchedIntent.getStringExtra("finalExtra"), equalTo("set in app"));
  }

  @Test
  public void testMethodDeeplinkWithOverrideParamAndQueryParam() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://methodDeepLinkOverride/set_in_url?queryParam=set_in_url"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
            .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);
    Intent launchedIntent = shadowActivity.peekNextStartedActivityForResult().intent;
    assertThat(launchedIntent.getComponent(),
            equalTo(new ComponentName(deepLinkActivity, MainActivity.class)));

    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getAction(), equalTo(MainActivity.ACTION_DEEP_LINK_INTENT));
    assertThat(launchedIntent.getStringExtra("param1"), equalTo("set_in_app"));
    assertThat(launchedIntent.getStringExtra("queryParam"), equalTo("set_in_app"));
  }

  @Test
  public void testIntentViaMethodResultWithParameter() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://host/methodResult/intent/someValue"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
            .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);
    Intent launchedIntent = shadowActivity.peekNextStartedActivityForResult().intent;
    assertThat(launchedIntent.getComponent(),
            equalTo(new ComponentName(deepLinkActivity, SecondActivity.class)));

    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getAction(), equalTo(MainActivity.ACTION_DEEP_LINK_INTENT));
    assertThat(launchedIntent.getStringExtra("parameter"), equalTo("someValue"));
  }

  @Test
  public void testTaskStackBuilderViaMethodResult() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://host/methodResult/taskStackBuilder"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowApplication shadowApplication = shadowOf(RuntimeEnvironment.application);
    Intent launchedIntent = shadowApplication.getNextStartedActivity();
    assertThat(launchedIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, SecondActivity.class)));
    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getAction(), equalTo(MainActivity.ACTION_DEEP_LINK_TASK_STACK_BUILDER));

    Intent parentIntent = shadowApplication.getNextStartedActivity();
    assertNotNull(parentIntent);
    assertThat(parentIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, MainActivity.class)));
    assertThat(parentIntent.getAction(), equalTo(MainActivity.ACTION_DEEP_LINK_TASK_STACK_BUILDER));
  }

  @Test
  public void testIntentAndTaskStackBuilderViaMethodResult() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://host/methodResult/intentAndTaskStackBuilder"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowApplication shadowApplication = shadowOf(RuntimeEnvironment.application);
    Intent launchedIntent = shadowApplication.getNextStartedActivity();
    assertThat(launchedIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, SecondActivity.class)));

    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getAction(), equalTo(MainActivity.ACTION_DEEP_LINK_INTENT_AND_TASK_STACK_BUILDER));

    Intent parentIntent = shadowApplication.getNextStartedActivity();
    assertNotNull(parentIntent);
    assertThat(parentIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, MainActivity.class)));
    assertThat(parentIntent.getAction(), equalTo(MainActivity.ACTION_DEEP_LINK_INTENT_AND_TASK_STACK_BUILDER));
  }

  @Test
  public void testPartialSegmentPlaceholderStart() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com/test123bar"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);
    Intent launchedIntent = shadowActivity.peekNextStartedActivityForResult().intent;
    assertThat(launchedIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, MainActivity.class)));

    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getStringExtra("arg_start"), equalTo("test123"));
    assertThat(launchedIntent.getAction(), equalTo(Intent.ACTION_VIEW));
    assertThat(launchedIntent.getData(), equalTo(Uri.parse("http://example.com/test123bar")));
    assertThat(launchedIntent.getStringExtra(DeepLink.URI),
      equalTo("http://example.com/test123bar"));
  }

  @Test
  public void testPartialSegmentPlaceholderEnd() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com/footest123"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);
    Intent launchedIntent = shadowActivity.peekNextStartedActivityForResult().intent;
    assertThat(launchedIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, MainActivity.class)));

    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getStringExtra("arg_end"), equalTo("test123"));
    assertThat(launchedIntent.getAction(), equalTo(Intent.ACTION_VIEW));
    assertThat(launchedIntent.getData(), equalTo(Uri.parse("http://example.com/footest123")));
    assertThat(launchedIntent.getStringExtra(DeepLink.URI),
      equalTo("http://example.com/footest123"));
  }

  @Test
  public void testQueryParams() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://classDeepLink?foo=bar"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);

    Intent launchedIntent = shadowActivity.peekNextStartedActivityForResult().intent;
    assertThat(launchedIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, MainActivity.class)));

    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getStringExtra("foo"), equalTo("bar"));
    assertThat(launchedIntent.getAction(), equalTo(Intent.ACTION_VIEW));
    assertThat(launchedIntent.getStringExtra(DeepLink.URI),
      equalTo("dld://classDeepLink?foo=bar"));
  }

  @Test
  public void testDecodedUriFragmentAndQueryParams() {
    String uri = "dld://classDeepLink?foo=bar&deep_link_fragment=query#hello%20world";
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        .putExtra(DeepLink.FRAGMENT, "source extra")
        .putExtra("unrelated", "preserved");
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
        .create().get();
    Intent launchedIntent = shadowOf(deepLinkActivity).peekNextStartedActivityForResult().intent;

    assertThat(launchedIntent.getComponent(),
        equalTo(new ComponentName(deepLinkActivity, MainActivity.class)));
    assertThat(launchedIntent.getStringExtra(DeepLink.FRAGMENT), equalTo("hello world"));
    assertThat(launchedIntent.getStringExtra("foo"), equalTo("bar"));
    assertThat(launchedIntent.getStringExtra("unrelated"), equalTo("preserved"));
    assertThat(launchedIntent.getStringExtra(DeepLink.URI), equalTo(uri));
  }

  @Test
  public void testUriWithoutFragmentDoesNotAddFragmentExtra() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://classDeepLink"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
        .create().get();
    Intent launchedIntent = shadowOf(deepLinkActivity).peekNextStartedActivityForResult().intent;

    assertFalse(launchedIntent.hasExtra(DeepLink.FRAGMENT));
  }

  @Test
  public void testEmptyUriFragment() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://classDeepLink#"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
        .create().get();
    Intent launchedIntent = shadowOf(deepLinkActivity).peekNextStartedActivityForResult().intent;

    assertThat(launchedIntent.getStringExtra(DeepLink.FRAGMENT), equalTo(""));
  }

  @Test
  public void testUriFragmentInMethodReturnedIntent() {
    Intent intent = new Intent(Intent.ACTION_VIEW,
        Uri.parse("dld://host/methodResult/intent/someValue#profile"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
        .create().get();
    Intent launchedIntent = shadowOf(deepLinkActivity).peekNextStartedActivityForResult().intent;

    assertThat(launchedIntent.getComponent(),
        equalTo(new ComponentName(deepLinkActivity, SecondActivity.class)));
    assertThat(launchedIntent.getStringExtra(DeepLink.FRAGMENT), equalTo("profile"));
    assertThat(launchedIntent.getStringExtra("parameter"), equalTo("someValue"));
  }

  @Test
  public void testQueryParamsWithBracket() {
    Intent intent =
      new Intent(Intent.ACTION_VIEW, Uri.parse("dld://classDeepLink?foo[max]=123"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);

    Intent launchedIntent = shadowActivity.peekNextStartedActivityForResult().intent;
    assertThat(launchedIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, MainActivity.class)));

    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getStringExtra("foo[max]"), equalTo("123"));
    assertThat(launchedIntent.getStringExtra(DeepLink.URI),
      equalTo("dld://classDeepLink?foo[max]=123"));
  }

  @Test
  public void testHttpScheme() {
    Intent intent = new Intent(Intent.ACTION_VIEW,
      Uri.parse("http://example.com/fooball?baz=something"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);

    Intent launchedIntent = shadowActivity.peekNextStartedActivityForResult().intent;
    assertThat(launchedIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, MainActivity.class)));

    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getStringExtra("baz"), equalTo("something"));
    assertThat(launchedIntent.getStringExtra("arg_end"), equalTo("ball"));
    assertThat(launchedIntent.getStringExtra(DeepLink.URI),
      equalTo("http://example.com/fooball?baz=something"));
  }


  @Test
  public void testTaskStackBuilderIntents() {
    Intent intent = new Intent(Intent.ACTION_VIEW,
      Uri.parse("http://example.com/deepLink/testid/testname/testplace"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowApplication shadowApplication = shadowOf(RuntimeEnvironment.application);
    Intent launchedIntent = shadowApplication.getNextStartedActivity();
    assertNotNull(launchedIntent);
    assertThat(launchedIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, SecondActivity.class)));

    assertThat(launchedIntent.getBooleanExtra(DeepLink.IS_DEEP_LINK, false), equalTo(true));
    assertThat(launchedIntent.getStringExtra("id"), equalTo("testid"));
    assertThat(launchedIntent.getStringExtra("name"), equalTo("testname"));
    assertThat(launchedIntent.getStringExtra("place"), equalTo("testplace"));
    assertThat(launchedIntent.getStringExtra(DeepLink.URI),
      equalTo("http://example.com/deepLink/testid/testname/testplace"));

    Intent parentIntent = shadowApplication.getNextStartedActivity();
    assertNotNull(parentIntent);
    assertThat(parentIntent.getComponent(),
      equalTo(new ComponentName(deepLinkActivity, MainActivity.class)));
    Intent nextNullIntent = shadowApplication.getNextStartedActivity();
    assertNull(nextNullIntent);
  }

  @Test
  public void testSupportsUri() throws Exception {
    Map<String, String> configurablePathSegmentReplacements = new HashMap<>();
    configurablePathSegmentReplacements.put("configurable-path-segment", "/obamaOs");
    configurablePathSegmentReplacements.put("configurable-path-segment-one", "/belong");
    configurablePathSegmentReplacements.put("configurable-path-segment-two", "/anywhere");
    DeepLinkDelegate deepLinkDelegate = new DeepLinkDelegate(
      new SampleModuleRegistry(),
      new LibraryDeepLinkModuleRegistry(),
      new BenchmarkDeepLinkModuleRegistry(RuntimeEnvironment.getApplication().getAssets()),
      new KaptLibraryDeepLinkModuleRegistry(),
      new KspLibraryDeepLinkModuleRegistry(RuntimeEnvironment.getApplication().getAssets()),
      configurablePathSegmentReplacements);
    assertThat(deepLinkDelegate.supportsUri("dld://classDeepLink"), equalTo(true));
    assertThat(deepLinkDelegate.supportsUri("some://weirdNonExistentUri"), equalTo(false));
  }

  @Test
  public void testSameLengthComponentsMismatch() throws Exception {
    Map<String, String> configurablePathSegmentReplacements = new HashMap<>();
    configurablePathSegmentReplacements.put("configurable-path-segment", "/obamaOs");
    configurablePathSegmentReplacements.put("configurable-path-segment-one", "/belong");
    configurablePathSegmentReplacements.put("configurable-path-segment-two", "/anywhere");
    DeepLinkDelegate deepLinkDelegate = new DeepLinkDelegate(
      new SampleModuleRegistry(),
      new LibraryDeepLinkModuleRegistry(),
      new BenchmarkDeepLinkModuleRegistry(RuntimeEnvironment.getApplication().getAssets()),
      new KaptLibraryDeepLinkModuleRegistry(),
      new KspLibraryDeepLinkModuleRegistry(RuntimeEnvironment.getApplication().getAssets()),
      configurablePathSegmentReplacements);
    assertThat(deepLinkDelegate.supportsUri("dld://classDeepLink"), equalTo(true));
    assertThat(deepLinkDelegate.supportsUri("dld://classDeepLinx"), equalTo(false));
  }

  @Test
  public void testConfigurablePathSegmentMatch() {
    Map<String, String> configurablePathSegmentReplacements = new HashMap<>();
    configurablePathSegmentReplacements.put("configurable-path-segment", "/obamaOs");
    configurablePathSegmentReplacements.put("configurable-path-segment-one", "/belong");
    configurablePathSegmentReplacements.put("configurable-path-segment-two", "/anywhere");
    DeepLinkDelegate deepLinkDelegate = new DeepLinkDelegate(
      new SampleModuleRegistry(),
      new LibraryDeepLinkModuleRegistry(),
      new BenchmarkDeepLinkModuleRegistry(RuntimeEnvironment.getApplication().getAssets()),
      new KaptLibraryDeepLinkModuleRegistry(),
      new KspLibraryDeepLinkModuleRegistry(RuntimeEnvironment.getApplication().getAssets()),
      configurablePathSegmentReplacements);
    assertThat(deepLinkDelegate.supportsUri("https://www.example.com/capnMcCains/bar"), equalTo(false));
    assertThat(deepLinkDelegate.supportsUri("https://www.example.com/obamaOs/bar"), equalTo(true));
  }

  @Test
  public void testMissingKeysThrowsIAException() {
    DeepLinkDispatch.setValidationExecutor(TestUtils.getImmediateExecutor());
    String message = "";
    try {
      Map<String, String> configurablePathSegmentReplacements = new HashMap<>();
      configurablePathSegmentReplacements.put("configurable-path-segment", "/obamaOs");
      DeepLinkDelegate deepLinkDelegate = new DeepLinkDelegate(
        new SampleModuleRegistry(),
        new LibraryDeepLinkModuleRegistry(),
        new BenchmarkDeepLinkModuleRegistry(RuntimeEnvironment.getApplication().getAssets()),
        new KaptLibraryDeepLinkModuleRegistry(),
        new KspLibraryDeepLinkModuleRegistry(RuntimeEnvironment.getApplication().getAssets()),
        configurablePathSegmentReplacements);
    } catch (IllegalArgumentException e) {
      message = e.getMessage();
    }

    //Alternatively, we could have used @Test(expected = IllegalArgumentException.class), but I wanted to assert this message.
    assertEquals("Keys not found in BaseDeepLinkDelegate's mapping of PathVariableReplacementValues. Missing keys are:\n" +
      "configurable-path-segment-one,\n" +
      "configurable-path-segment-two.\n" +
      "Keys in mapping are:\n" +
      "configurable-path-segment.", message);
  }

  @Test
  public void testPathSegmentUriNoMatch() {
    Map<String, String> configurablePathSegmentReplacements = new HashMap<>();
    configurablePathSegmentReplacements.put("configurable-path-segment", "/obamaOs");
    configurablePathSegmentReplacements.put("configurable-path-segment-one", "/belong");
    configurablePathSegmentReplacements.put("configurable-path-segment-two", "/anywhere");
    DeepLinkDelegate deepLinkDelegate = new DeepLinkDelegate(
      new SampleModuleRegistry(),
      new LibraryDeepLinkModuleRegistry(),
      new BenchmarkDeepLinkModuleRegistry(RuntimeEnvironment.getApplication().getAssets()),
      new KaptLibraryDeepLinkModuleRegistry(),
      new KspLibraryDeepLinkModuleRegistry(RuntimeEnvironment.getApplication().getAssets()),
      configurablePathSegmentReplacements);
    assertThat(deepLinkDelegate.supportsUri("https://www.example.com/<capnMccains>/bar"), equalTo(false));
    assertThat(deepLinkDelegate.supportsUri("https://www.example.com/<obamaOs>/bar"), equalTo(false));
  }

  @Test
  public void testTwoConfigurablePathSegmentsMatch() {
    Map<String, String> configurablePathSegmentReplacements = new HashMap<>();
    configurablePathSegmentReplacements.put("configurable-path-segment", "/obamaOs");
    configurablePathSegmentReplacements.put("configurable-path-segment-one", "/belong");
    configurablePathSegmentReplacements.put("configurable-path-segment-two", "/anywhere");
    DeepLinkDelegate deepLinkDelegate = new DeepLinkDelegate(
      new SampleModuleRegistry(),
      new LibraryDeepLinkModuleRegistry(),
      new BenchmarkDeepLinkModuleRegistry(RuntimeEnvironment.getApplication().getAssets()),
      new KaptLibraryDeepLinkModuleRegistry(),
      new KspLibraryDeepLinkModuleRegistry(RuntimeEnvironment.getApplication().getAssets()),
      configurablePathSegmentReplacements);
    assertThat(deepLinkDelegate.supportsUri("https://www.example.com/anywhere/belong/foo"), equalTo(false));
    assertThat(deepLinkDelegate.supportsUri("https://www.example.com/belong/anywhere/foo"), equalTo(true));
  }

  @Test
  public void testMoreConcreteMatch() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("placeholder://host/somePathOne/somePathTwo/somePathThree"));
    testMatchConcreteness(intent);
  }

  @Test
  public void testMoreConcreteMatchAlt() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("placeholder://host/somePathOneAlt/somePathTwoAlt/somePathThreeAlt"));
    testMatchConcreteness(intent);
  }

  @Test
  public void testMoreConcreteMatchMany() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("placeholder://host/somePathOneMany/somePathTwoMany/somePathThreeMany"));
    testMatchConcreteness(intent);
  }

  private void testMatchConcreteness(Intent intent) {
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
          .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);
    Intent launchedIntent = shadowActivity.peekNextStartedActivityForResult().intent;
    assertThat(launchedIntent.getComponent(),
          equalTo(new ComponentName(deepLinkActivity, LibraryActivity.class)));
  }

  @Test
  public void testNullDeepLinkMethodResult() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://host/methodResult/null"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);
    assertNull(shadowActivity.peekNextStartedActivityForResult());
  }

  @Test
  public void testNullTaskStackBuilder() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://host/taskStackBuilder/null"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);
    assertNull(shadowActivity.peekNextStartedActivityForResult());
  }

  @Test
  public void testNullIntent() {
    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("dld://host/intent/null"));
    DeepLinkActivity deepLinkActivity = Robolectric.buildActivity(DeepLinkActivity.class, intent)
      .create().get();
    ShadowActivity shadowActivity = shadowOf(deepLinkActivity);
    assertNull(shadowActivity.peekNextStartedActivityForResult());
  }
}

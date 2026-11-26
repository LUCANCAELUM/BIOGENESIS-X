# BIOGENESIS X

**The operating system for living farms.**

BIOGENESIS X is an agricultural intelligence app for Android. It brings together live weather, soil and biodiversity data with AI, and turns them into clear guidance on what to do on the farm and when. It is designed first for smallholder and commercial farmers in Kenya and East Africa, and works anywhere in the world.

## The idea

Farm data is plentiful but scattered. Forecasts, soil maps, pest records and plant problems all live in different places, and none of them knows what a particular farmer cares about. BIOGENESIS X combines them into one picture of the farm and weighs the signals according to the farmer's own priorities: yield, water saving, low cost and avoiding risk.

## What it does

### Command center
The home screen shows a **Farm advantage score** out of 100, built from soil condition, water balance, heat stress, disease pressure and nearby pest sightings. It shows how much each factor counts toward the score. It also recommends the best day this week to plant, spray, irrigate and harvest, and lists plain-language alerts for heavy rain, heat, long humid spells and dry weeks.

### Priority weighting
Four sliders set what matters most to the farmer: yield, water saving, low cost and avoiding risk. They change the weight of each factor in the score and the ranking of every recommended day.

### My farm
Farmers set their location by GPS or coordinates, name their farm, add crops with planting dates and save their preferences. Supported crops include maize, beans, tomatoes, potatoes, rice, bananas, coffee and tea.

### Biological twin
A cross-section of the farm's soil layers shows modelled moisture at four depths, with schematic roots sized for the chosen crop. Each layer is labelled with its depth and moisture value.

### RootMind
The soil intelligence module shows pH, organic carbon and clay content for the farm's location, and calculates a soil health estimate. Farmers can enter their own laboratory pH and organic matter results, which take priority over the map values.

### Plant doctor
The farmer photographs a plant, an insect or a root problem and adds notes. The AI reads the photo and returns:
1. A probable diagnosis
2. A confidence level
3. The visible evidence
4. Alternative explanations
5. Tests to verify the cause
6. Treatment, starting with integrated pest management and including biological options with their mechanism and safety notes
7. Prevention strategies

If a photo is not enough, the app says what to photograph next.

### Disease radar
Each day shows the number of hours with humidity at or above 90% and temperatures of 10–25°C, a proxy for the leaf wetness that favours blight-type diseases. The screen turns this into a daily risk level and adds a spray-window rating for every day, based on wind, rain timing and humidity.

### Insect intelligence
A list of insect sightings reported within 25 km over the last 30 days shows what is active around the farm.

### FutureFarm
A seven-day what-if simulator uses the real forecast. The farmer changes rainfall, irrigation and fertilizer and sees the effect on soil moisture, water-stress days, crop water use, yield and cost.

### Farm brain
A conversational AI agronomist with knowledge of plant pathology, soil science, entomology, microbiology and agronomy. It already knows the farm's weather, soil and crops, so it can answer in context. It replies in English or Kiswahili.

### Offline use
The most recent data is saved on the phone and shown when there is no signal, with the time it was last updated.

## Data sources

| Source | Provides |
|---|---|
| Open-Meteo | Forecast, humidity, wind, evapotranspiration, modelled soil moisture and soil temperature |
| ISRIC SoilGrids | Soil pH, organic carbon and clay content |
| iNaturalist | Nearby insect sightings |
| Google Gemini | Photo analysis and the Farm brain assistant |

The weather, soil and insect sources need no account. The AI features use the farmer's own free Gemini key, which stays on the device.

## Scientific principles

- **Measured, inferred and simulated information are kept separate.** Screens say what is modelled, community-reported or simulated.
- **Soil moisture is modelled, not probed.** It comes from a weather and satellite model, not from a sensor in the field.
- **Soil maps are coarse.** The soil data is a global 250 m estimate, so laboratory results take priority when entered.
- **Soil microbes are never identified from photos or basic data.** Naming microorganisms requires laboratory sequencing.
- **Risk is not diagnosis.** Disease radar shows conditions that favour disease, which must be confirmed in the field.
- **Simulations are estimates, not guarantees.**
- **AI answers carry stated confidence.** High-impact decisions, such as chemical treatments, should be confirmed with an agricultural extension officer.

## Built with

Kotlin, Jetpack Compose, Material 3, Ktor, Coil, and Jetpack DataStore for native Android.
